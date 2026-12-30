/* Cross-platform regression test for file-transfer symlink, reparse-point, and FIFO rejection. */
#ifndef _POSIX_C_SOURCE
#define _POSIX_C_SOURCE 200809L
#endif
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#if defined(_WIN32)
#define WIN32_LEAN_AND_MEAN
#include <windows.h>
#include <direct.h>
#else
#include <sys/stat.h>
#include <unistd.h>
#endif

extern int32_t bd_win_file_write_chunk(const uint8_t *name, size_t name_len, uint64_t offset, const uint8_t *data, size_t data_len);
extern int64_t bd_win_file_size(const uint8_t *name, size_t name_len);
extern int32_t bd_win_file_list(uint8_t *dst, size_t cap);
extern int32_t bd_win_file_read_chunk(const uint8_t *name, size_t name_len, uint64_t offset, uint8_t *out_buf, size_t out_cap);
#if defined(__linux__)
int32_t bd_linux_gui_run(int32_t auto_wan) { (void)auto_wan; return -1; }
#endif

static void write_file(const char *path, const char *txt) {
    FILE *f = fopen(path, "wb");
    if (!f) { perror(path); exit(2); }
    fwrite(txt, 1, strlen(txt), f);
    fclose(f);
}

static void assert_file_eq(const char *path, const char *want) {
    FILE *f = fopen(path, "rb");
    if (!f) { perror(path); exit(3); }
    char buf[128] = {0};
    size_t n = fread(buf, 1, sizeof(buf) - 1, f);
    fclose(f);
    if (n != strlen(want) || memcmp(buf, want, n) != 0) {
        fprintf(stderr, "FAIL: %s contains '%s', expected '%s'\n", path, buf, want);
        exit(4);
    }
}

int main(void) {
    const char *env_home =
#if defined(_WIN32)
        getenv("USERPROFILE");
#else
        getenv("HOME");
#endif
    if (!env_home || !env_home[0]) { fprintf(stderr, "FAIL: missing HOME/USERPROFILE\n"); return 1; }

    char dl[512], out_dir[512], secret[600], victim[600], ok_sym[600], part_sym[600];
    snprintf(dl, sizeof(dl), "%s/Downloads/BloodDesk", env_home);
    snprintf(out_dir, sizeof(out_dir), "%s/outside", env_home);
    snprintf(secret, sizeof(secret), "%s/secret.txt", out_dir);
    snprintf(victim, sizeof(victim), "%s/victim.txt", out_dir);
    snprintf(ok_sym, sizeof(ok_sym), "%s/secret.txt", dl);
    snprintf(part_sym, sizeof(part_sym), "%s/victim.txt.part", dl);

#if defined(_WIN32)
    char d1[512]; snprintf(d1, sizeof(d1), "%s/Downloads", env_home);
    _mkdir(d1); _mkdir(dl); _mkdir(out_dir);
#else
    char d1[512]; snprintf(d1, sizeof(d1), "%s/Downloads", env_home);
    mkdir(d1, 0700); mkdir(dl, 0700); mkdir(out_dir, 0700);
#endif
    write_file(secret, "TOP_SECRET");
    write_file(victim, "ORIGINAL");

    int checked_links = 0;
#if defined(_WIN32)
    char sym_dir[600];
    snprintf(sym_dir, sizeof(sym_dir), "%s/junc.txt", dl);
    char cmd[1400];
    snprintf(cmd, sizeof(cmd), "mklink /J \"%s\" \"%s\" >nul 2>nul", sym_dir, out_dir);
    if (system(cmd) == 0) {
        checked_links = 1;
        int64_t jsz = bd_win_file_size((const uint8_t *)"junc.txt", 8);
        RemoveDirectoryA(sym_dir);
        if (jsz >= 0) {
            fprintf(stderr, "FAIL: junction reported size\n"); return 5;
        }
    }
    if (CreateSymbolicLinkA(ok_sym, secret, 0) && CreateSymbolicLinkA(part_sym, victim, 0)) {
        checked_links = 1;
        uint8_t buf[64] = {0};
        if (bd_win_file_size((const uint8_t *)"secret.txt", 10) >= 0) { fprintf(stderr, "FAIL: win symlink size\n"); return 6; }
        if (bd_win_file_read_chunk((const uint8_t *)"secret.txt", 10, 0, buf, sizeof(buf)) >= 0) { fprintf(stderr, "FAIL: win symlink read\n"); return 7; }
        if (bd_win_file_write_chunk((const uint8_t *)"victim.txt", 10, 0, (const uint8_t *)"OVERWRITTEN", 11) >= 0) { fprintf(stderr, "FAIL: win symlink write\n"); return 8; }
        assert_file_eq(victim, "ORIGINAL");
    }
#else
    if (symlink(secret, ok_sym) != 0 || symlink(victim, part_sym) != 0) { perror("symlink"); return 9; }
    char fifo_p[600];
    snprintf(fifo_p, sizeof(fifo_p), "%s/pipe.txt", dl);
    if (mkfifo(fifo_p, 0600) != 0) { perror("mkfifo"); return 10; }
    checked_links = 1;
    uint8_t list[4096] = {0};
    int32_t lsz = bd_win_file_list(list, sizeof(list));
    if (lsz < 0 || strstr((char *)list, "secret.txt") || strstr((char *)list, "pipe.txt")) {
        fprintf(stderr, "FAIL: symlink/fifo listed: %s\n", (char *)list); return 11;
    }
    if (bd_win_file_size((const uint8_t *)"secret.txt", 10) >= 0) { fprintf(stderr, "FAIL: symlink size\n"); return 12; }
    uint8_t buf[64] = {0};
    if (bd_win_file_read_chunk((const uint8_t *)"secret.txt", 10, 0, buf, sizeof(buf)) >= 0) { fprintf(stderr, "FAIL: symlink read\n"); return 13; }
    if (bd_win_file_read_chunk((const uint8_t *)"pipe.txt", 8, 0, buf, sizeof(buf)) >= 0) { fprintf(stderr, "FAIL: fifo read\n"); return 14; }
    if (bd_win_file_write_chunk((const uint8_t *)"victim.txt", 10, 0, (const uint8_t *)"OVERWRITTEN", 11) >= 0) { fprintf(stderr, "FAIL: symlink write\n"); return 15; }
    assert_file_eq(victim, "ORIGINAL");
#endif

    // Normal upload -> commit -> size -> list -> read roundtrip must keep working everywhere.
    if (bd_win_file_write_chunk((const uint8_t *)"ok.txt", 6, 0, (const uint8_t *)"HELLO", 5) != 5) { fprintf(stderr, "FAIL: normal write\n"); return 16; }
    if (bd_win_file_write_chunk(NULL, 0, UINT64_MAX - 1ull, NULL, 0) != 0) { fprintf(stderr, "FAIL: normal commit\n"); return 17; }
    if (bd_win_file_size((const uint8_t *)"ok.txt", 6) != 5) { fprintf(stderr, "FAIL: normal size\n"); return 18; }
    uint8_t rbuf[32] = {0};
    if (bd_win_file_read_chunk((const uint8_t *)"ok.txt", 6, 0, rbuf, sizeof(rbuf)) != 5 || memcmp(rbuf, "HELLO", 5) != 0) {
        fprintf(stderr, "FAIL: normal read\n"); return 19;
    }
    uint8_t lbuf[4096] = {0};
    bd_win_file_list(lbuf, sizeof(lbuf));
    if (!strstr((char *)lbuf, "ok.txt|5")) { fprintf(stderr, "FAIL: normal list '%s'\n", (char *)lbuf); return 20; }
    printf("PASS: file transfer nofollow/roundtrip test (links_checked=%d)\n", checked_links);
    return 0;
}
