package com.blooddesk.app;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Complete 8-language localization engine for BloodDesk Android (zero dependencies):
 * ES (Español), EN (English), FR (Français), DE (Deutsch), PT (Português),
 * IT (Italiano), JA (日本語), ZH (中文).
 */
public final class I18n {
    public static final String[] CODES = { "es", "en", "fr", "de", "pt", "it", "ja", "zh" };
    public static final String[] LABELS = { "ES", "EN", "FR", "DE", "PT", "IT", "JA", "ZH" };

    // Index: 0=es, 1=en, 2=fr, 3=de, 4=pt, 5=it, 6=ja, 7=zh
    private static volatile int langIdx = detectDeviceLang();
    private static final Map<String, String[]> DICT = new HashMap<>();

    static {
        add("Settings", "Ajustes", "Settings", "Paramètres", "Einstellungen", "Ajustes", "Impostazioni", "設定", "设置");
        add("Connect to a computer", "Conectar a un ordenador", "Connect to a computer", "Connecter un ordinateur", "Mit PC verbinden", "Conectar a um computador", "Connetti a un computer", "PCに接続", "连接到电脑");
        add("PC access code", "Código del PC", "PC access code", "Code d'accès PC", "PC-Zugangscode", "Código do PC", "Codice accesso PC", "PCアクセスコード", "电脑访问码");
        add("Go", "Entrar", "Go", "Aller", "Los", "Entrar", "Vai", "接続", "连接");
        add("Scan QR", "Escanear QR", "Scan QR", "Scanner QR", "QR scannen", "Ler QR", "Scansiona QR", "QRスキャン", "扫描二维码");
        add("Paste code", "Pegar código", "Paste code", "Coller code", "Code einfügen", "Colar código", "Incolla codice", "貼り付け", "粘贴代码");
        add("No code in clipboard.", "No hay ningún código copiado.", "No code in clipboard.", "Aucun code copié.", "Kein Code in der Zwischenablage.", "Nenhum código copiado.", "Nessun codice negli appunti.", "クリップボードにコードがありません。", "剪贴板中没有访问码。");
        add("Use", "Usar", "Use", "Utiliser", "Nutzen", "Usar", "Usa", "使う", "使用");
        add("Manual host (IP / URL)", "Conexión manual (IP / Contraseña fija)", "Manual host (IP / Unattended pass)", "Connexion manuelle (IP / Mot de passe)", "Manuell (IP / Dauer-Passwort)", "Conexão manual (IP / Senha fixa)", "Connessione manuale (IP / Password)", "手動接続 (IP / 固定パスワード)", "手动连接 (IP / 固定密码)");
        add("Computers", "Ordenadores", "Computers", "Ordinateurs", "Computer", "Computadores", "Computer", "保存済みPC", "已保存电脑");
        add("Connect manually", "Conectar manualmente", "Connect manually", "Connecter manuellement", "Manuell verbinden", "Conectar manualmente", "Connetti manualmente", "手動で接続", "手动连接");
        add("PIN / Password", "PIN o contraseña", "PIN / Password", "PIN / Mot de passe", "PIN / Passwort", "PIN / Senha", "PIN / Password", "PIN / パスワード", "PIN / 密码");
        add("Copied 4G code", "Código 4G copiado", "Copied 4G code", "Code 4G copié", "4G-Code kopiert", "Código 4G copiado", "Codice 4G copiato", "4Gコードを検出", "已检测 4G 访问码");
        add("Wi-Fi code · ", "Código LAN · ", "LAN code · ", "Code LAN · ", "LAN-Code · ", "Código LAN · ", "Codice LAN · ", "LANコード · ", "局域网代码 · ");
        add("Computers you connect to will appear here.", "Los equipos a los que te conectes aparecerán aquí.", "Computers you connect to will appear here.", "Les ordinateurs récents apparaîtront ici.", "Verbundene PCs erscheinen hier.", "Os computadores conectados aparecerão aqui.", "I computer connessi appariranno qui.", "接続したPCがここに表示されます。", "连接过的电脑会显示在这里。");
        add("My PC", "Mi PC", "My PC", "Mon PC", "Mein PC", "Meu PC", "Il mio PC", "マイPC", "我的电脑");
        add("Open", "Entrar", "Open", "Ouvrir", "Öffnen", "Abrir", "Apri", "開く", "打开");
        add("Options", "Opciones", "Options", "Options", "Optionen", "Opções", "Opzioni", "オプション", "选项");
        add("Rename computer", "Cambiar nombre", "Rename computer", "Renommer", "Umbenennen", "Renomear", "Rinomina", "名前を変更", "重命名");
        add("Remove from saved", "Eliminar de guardados", "Remove from saved", "Supprimer", "Entfernen", "Remover", "Rimuovi", "削除", "删除");
        add("Saved computer", "Ordenador guardado", "Saved computer", "Ordinateur enregistré", "Gespeicherter PC", "Computador salvo", "Computer salvato", "保存済みPC", "已保存电脑");
        add("Save name", "Guardar nombre", "Save name", "Enregistrer", "Speichern", "Salvar nome", "Salva nome", "保存", "保存名称");
        add("Computer name", "Nombre del ordenador", "Computer name", "Nom de l'ordinateur", "PC-Name", "Nome do computador", "Nome del computer", "PC名", "电脑名称");
        add("e.g. Home PC...", "Ej: PC Casa, Oficina...", "e.g. Home PC...", "Ex : PC Maison...", "z. B. Heim-PC...", "Ex: PC Casa...", "Es: PC Casa...", "例: 自宅PC...", "例如：家用电脑...");
        add("Camera permission is required to scan QR codes.", "Permiso de cámara necesario para leer el QR.", "Camera permission is required to scan QR codes.", "Permission caméra requise pour le QR.", "Kameraberechtigung für QR erforderlich.", "Permissão da câmera necessária para QR.", "Permesso fotocamera necessario per QR.", "QR読み取りにはカメラ権限が必要です。", "扫描二维码需要相机权限。");
        add("Unrecognized code. Copy the full code shown on your PC.", "Código no reconocido. Copia el código completo de tu PC.", "Unrecognized code. Copy the full code shown on your PC.", "Code non reconnu. Copiez le code complet du PC.", "Code nicht erkannt. Vollständigen PC-Code kopieren.", "Código inválido. Copie o código completo do PC.", "Codice non valido. Copia il codice completo dal PC.", "コードが無効です。PCのコードを確認してください。", "无法识别访问码，请复制电脑上的完整代码。");
        add("My Remote PC", "Mi PC remoto", "My Remote PC", "PC distant", "Remote-PC", "PC Remoto", "PC Remoto", "リモートPC", "远程电脑");
        add("Enter host and session PIN.", "Introduce dirección y PIN o contraseña.", "Enter host and PIN/password.", "Saisissez l'adresse et le PIN.", "Adresse und PIN/Passwort eingeben.", "Informe o endereço e PIN/senha.", "Inserisci indirizzo e PIN/password.", "アドレスとPINを入力してください。", "请输入地址和 PIN/密码。");
        add("Invalid port.", "Puerto inválido.", "Invalid port.", "Port invalide.", "Ungültiger Port.", "Porta inválida.", "Porta non valida.", "無効なポートです。", "端口无效。");
        add("Connecting to ", "Conectando con ", "Connecting to ", "Connexion à ", "Verbinde mit ", "Conectando a ", "Connessione a ", "接続中: ", "正在连接 ");
        add("Session closed", "Sesión finalizada", "Session closed", "Session fermée", "Sitzung beendet", "Sessão encerrada", "Sessione chiusa", "セッション終了", "会话已结束");
        add("Press back again to disconnect", "Pulsa atrás otra vez para desconectar", "Press back again to disconnect", "Appuyez encore pour déconnecter", "Erneut drücken zum Trennen", "Toque novamente para desconectar", "Premi ancora per disconnettere", "もう一度押すと切断します", "再按一次返回以断开连接");
        add("Reconnecting ", "Reconectando ", "Reconnecting ", "Reconnexion ", "Verbinde neu ", "Reconectando ", "Riconnessione ", "再接続中 ", "正在重连 ");
        add("Invalid PIN or session locked.", "PIN/contraseña incorrectos o sesión bloqueada.", "Invalid PIN/password or locked.", "PIN/mot de passe invalide.", "PIN/Passwort falsch oder gesperrt.", "PIN/senha inválidos ou bloqueado.", "PIN/password errati o bloccato.", "PINまたはパスワードが違います。", "PIN 或密码错误，或会话已锁定。");
        add("Connection lost. Check BloodDesk on your PC.", "Conexión perdida. Comprueba BloodDesk en tu PC.", "Connection lost. Check BloodDesk on your PC.", "Connexion perdue. Vérifiez BloodDesk sur PC.", "Verbindung getrennt. Prüfe BloodDesk am PC.", "Conexão perdida. Verifique o BloodDesk no PC.", "Connessione persa. Controlla BloodDesk sul PC.", "接続が切れました。PCのBloodDeskを確認してください。", "连接已断开，请检查电脑端 BloodDesk。");

        // Radial wheel & session actions
        add("Keys", "Teclado", "Keys", "Clavier", "Tastatur", "Teclado", "Tastiera", "キーボード", "键盘");
        add("Shortcuts", "Atajos", "Shortcuts", "Raccourcis", "Tasten", "Atalhos", "Tasti", "ショートカット", "快捷键");
        add("Game", "Juego", "Game", "Jeu", "Spiel", "Jogo", "Gioco", "ゲーム", "游戏手柄");
        add("Right Click", "Clic Dcho", "Right Click", "Clic Droit", "Rechtsklick", "Botão Dir.", "Tasto Dx", "右クリック", "右键点击");
        add("View", "Vista", "View", "Vue", "Ansicht", "Tela", "Vista", "表示", "画面");
        add("More", "Más", "More", "Plus", "Mehr", "Mais", "Altro", "その他", "更多");
        add("Fast", "Rápido", "Fast", "Rapide", "Schnell", "Rápido", "Veloce", "高速", "流畅");
        add("Sharp", "Nítido", "Sharp", "Net", "Scharf", "Nítido", "Nitido", "鮮明", "高清");
        add("Exact", "Exacto", "Exact", "Exact", "Exakt", "Exato", "Esatto", "原画", "无损");
        add("Fit/Fill", "Encajar", "Fit/Fill", "Ajuster", "Anpassen", "Ajustar", "Adatta", "画面調整", "缩放适应");
        add("Mouse", "Ratón", "Mouse", "Souris", "Maus", "Mouse", "Mouse", "マウス", "鼠标模式");
        add("Touch", "Táctil", "Touch", "Tactile", "Touch", "Toque", "Touch", "タッチ", "触控模式");
        add("Rotate", "Girar", "Rotate", "Pivoter", "Drehen", "Girar", "Ruota", "回転", "旋转屏幕");
        add("Tasks", "Tareas", "Tasks", "Tâches", "Tasks", "Tarefas", "Attività", "タスク", "任务管理器");
        add("Send clip", "Enviar txt", "Send clip", "Envoyer", "Senden", "Enviar txt", "Invia txt", "送信", "发送剪贴板");
        add("Pull clip", "Traer txt", "Pull clip", "Recevoir", "Holen", "Trazer txt", "Prendi txt", "取得", "获取剪贴板");
        add("Send file", "Enviar archivo", "Send file", "Envoyer fichier", "Datei senden", "Enviar arquivo", "Invia file", "ファイル送信", "发送文件");
        add("Photo · File", "Foto · Archivo", "Photo · File", "Photo · Fichier", "Foto · Datei", "Foto · Arquivo", "Foto · File", "写真・ファイル", "照片 · 文件");
        add("File · Audio", "Archivo · Audio", "File · Audio", "Fichier · Audio", "Datei · Audio", "Arquivo · Áudio", "File · Audio", "ファイル・音声", "文件 · 音频");
        add("Sending ", "Enviando ", "Sending ", "Envoi de ", "Sende ", "Enviando ", "Invio ", "送信中: ", "正在发送 ");
        add("Sent to PC: ", "Enviado al PC: ", "Sent to PC: ", "Envoyé au PC : ", "An PC gesendet: ", "Enviado ao PC: ", "Inviato al PC: ", "PCへ送信完了: ", "已发送到电脑: ");
        add("Upload failed: ", "Error al enviar: ", "Upload failed: ", "Échec envoi : ", "Upload fehlgeschlagen: ", "Falha ao enviar: ", "Errore invio: ", "送信失敗: ", "上传失败: ");
        add("No active connection for upload.", "Sin conexión activa para enviar.", "No active connection for upload.", "Aucune connexion active.", "Keine aktive Verbindung.", "Sem conexão ativa.", "Nessuna connessione attiva.", "接続されていません。", "未连接到电脑。");
        add("Lock zoom", "Bloq. zoom", "Lock zoom", "Verr. zoom", "Zoom sperr.", "Trav. zoom", "Blocca zoom", "ズーム固定", "锁定缩放");
        add("Show FPS", "Ver FPS", "Show FPS", "Aff. FPS", "FPS zeigen", "Ver FPS", "Mostra FPS", "FPS表示", "显示帧率");
        add("View only", "Solo ver", "View only", "Voir seul", "Nur sehen", "Só ver", "Solo vista", "閲覧のみ", "仅查看");
        add("Control", "Control", "Control", "Contrôle", "Steuerung", "Controle", "Controllo", "操作", "控制");
        add("Exit", "Salir", "Exit", "Quitter", "Beenden", "Sair", "Esci", "終了", "断开");
        add("Back", "Volver", "Back", "Retour", "Zurück", "Voltar", "Indietro", "戻る", "返回");
        add("Torch", "Linterna", "Torch", "Lampe", "Licht", "Lanterna", "Torcia", "ライト", "手电筒");
        add("Point at the BloodDesk QR on your PC", "Enfoca el código QR de BloodDesk en tu PC", "Point at the BloodDesk QR on your PC", "Visez le QR BloodDesk sur votre PC", "Auf den BloodDesk-QR am PC richten", "Aponte para o QR do BloodDesk no PC", "Inquadra il QR di BloodDesk sul PC", "PCのBloodDesk QRコードに合わせてください", "对准电脑端 BloodDesk 二维码");
        add("Grant camera permission", "Activa el permiso de cámara", "Grant camera permission", "Autorisez la caméra", "Kamerazugriff erlauben", "Permita o uso da câmera", "Consenti fotocamera", "カメラを許可してください", "请授予相机权限");
        add("Could not open camera", "No se pudo abrir la cámara", "Could not open camera", "Impossible d'ouvrir la caméra", "Kamera konnte nicht geöffnet werden", "Não foi possível abrir a câmera", "Impossibile aprire la fotocamera", "カメラを開けませんでした", "无法打开相机");

        // Sheets, clipboard, keyboard
        add("Quality", "Calidad", "Quality", "Qualité", "Qualität", "Qualidade", "Qualità", "画質", "画质");
        add("Fit", "Encajar", "Fit", "Ajuster", "Anpassen", "Ajustar", "Adatta", "合わせる", "适应");
        add("Fill", "Llenar", "Fill", "Remplir", "Füllen", "Preencher", "Riempi", "全画面", "填充");
        add("Pointer speed", "Velocidad", "Pointer speed", "Vitesse", "Tempo", "Velocidade", "Velocità", "速度", "指针速度");
        add("Precise", "Preciso", "Precise", "Précis", "Präzise", "Preciso", "Preciso", "精密", "精准");
        add("Normal", "Normal", "Normal", "Normal", "Normal", "Normal", "Normal", "標準", "标准");
        add("Follow cursor", "Seguir cursor", "Follow cursor", "Suivre curseur", "Cursor folgen", "Seguir cursor", "Segui cursore", "カーソル追従", "跟随光标");
        add("Edge scroll", "Scroll lateral", "Edge scroll", "Défil. bord", "Rand-Scroll", "Scroll lateral", "Scroll bordo", "端スクロール", "边缘滚动");
        add("Language", "Idioma", "Language", "Langue", "Sprache", "Idioma", "Lingua", "言語", "语言");
        add("On", "Sí", "On", "Oui", "An", "Sim", "Sì", "オン", "开");
        add("Off", "No", "Off", "Non", "Aus", "Não", "No", "オフ", "关");
        add("Close", "Cerrar", "Close", "Fermer", "Schließen", "Fechar", "Chiudi", "閉じる", "关闭");
        add("Hide keyboard", "Ocultar teclado", "Hide keyboard", "Masquer clavier", "Tastatur aus", "Ocultar teclado", "Nascondi tastiera", "キーボードを閉じる", "隐藏键盘");
        add("Copy", "Copiar", "Copy", "Copier", "Kopieren", "Copiar", "Copia", "コピー", "复制");
        add("Paste", "Pegar", "Paste", "Coller", "Einfügen", "Colar", "Incolla", "貼付", "粘贴");
        add("Draft", "Dictar", "Draft", "Dicter", "Diktat", "Ditar", "Detta", "入力", "语音输入");
        add("Use voice mic or type here...", "Usa el micrófono o escribe aquí...", "Use voice mic or type here...", "Dictez ou saisissez ici...", "Sprechen oder tippen...", "Use o microfone ou digite...", "Detta o scrivi qui...", "音声または文字を入力...", "语音或输入文字...");
        add("Send text to PC", "Enviar texto al PC", "Send text to PC", "Envoyer au PC", "An PC senden", "Enviar para o PC", "Invia al PC", "PCへ送信", "发送到电脑");
        add("Type or dictate to PC", "Escribir o dictar al PC", "Type or dictate to PC", "Écrire ou dicter au PC", "An PC tippen", "Digitar para o PC", "Scrivi al PC", "PCへテキスト送信", "发送文字到电脑");
        add("Clipboard sent to PC", "Portapapeles enviado al PC", "Clipboard sent to PC", "Presse-papiers envoyé", "An PC gesendet", "Enviado ao PC", "Inviato al PC", "PCへ送信しました", "已发送到电脑");
        add("Clipboard is empty", "Portapapeles vacío", "Clipboard is empty", "Presse-papiers vide", "Zwischenablage leer", "Vazio", "Appunti vuoti", "空です", "剪贴板为空");
        add("Clipboard requested", "Portapapeles solicitado", "Clipboard requested", "Presse-papiers demandé", "Angefordert", "Solicitado", "Richiesto", "取得リクエスト済", "已请求剪贴板");
        add("PC clipboard copied to phone", "Portapapeles del PC copiado en tu móvil", "PC clipboard copied to phone", "Presse-papiers PC copié", "PC-Zwischenablage kopiert", "Copiado do PC", "Copiato dal PC", "PCからコピーしました", "已复制电脑剪贴板");
        add("Game pad ON (WASD + Camera)", "Modo Juego ON (WASD + Cámara)", "Game pad ON (WASD + Camera)", "Mode Jeu ON (WASD)", "Spielmodus AN (WASD)", "Modo Jogo ON (WASD)", "Modalità Gioco ON (WASD)", "ゲームパッド ON (WASD)", "游戏手柄已开启 (WASD)");
        add("Game pad OFF", "Modo Juego OFF", "Game pad OFF", "Mode Jeu OFF", "Spielmodus AUS", "Modo Jogo OFF", "Modalità Gioco OFF", "ゲームパッド OFF", "游戏手柄已关闭");
        add("Control on", "Control activo", "Control on", "Contrôle actif", "Steuerung an", "Controle ativo", "Controllo attivo", "操作オン", "已开启控制");
        add("Just now", "Ahora", "Just now", "À l'instant", "Gerade eben", "Agora", "Ora", "たった今", "刚刚");
        add("1 finger moves · tap clicks · 2 fingers right-click / zoom",
            "1 dedo mueve · toque clic · 2 dedos o mantener clic dcho",
            "1 finger moves · tap clicks · 2 fingers / hold right-click",
            "1 doigt déplace · 2 doigts ou appui long clic droit",
            "1 Finger bewegt · 2 Finger / Halten Rechtsklick",
            "1 dedo move · 2 dedos ou segurar botão direito",
            "1 dito muove · 2 dita o tieni premuto tasto destro",
            "1本指移動・タップクリック・2本指/長押し右クリック",
            "单指移动 · 点击左键 · 双指或长按右键");
        add("Direct tap · long-press right-click · 2 fingers zoom",
            "Toque clic directo · mantener clic dcho · 2 dedos zoom",
            "Direct tap · long-press right-click · 2 fingers zoom",
            "Appui direct · appui long clic droit · 2 doigts zoom",
            "Direkt tippen · Halten Rechtsklick · 2 Finger Zoom",
            "Toque direto · segurar botão dir. · 2 dedos zoom",
            "Tocco diretto · tieni premuto tasto dx · 2 dita zoom",
            "直接タップ・長押し右クリック・2本指ズーム",
            "直接点击 · 长按右键 · 双指缩放");
        add("Update available", "Nueva versión", "Update available", "Mise à jour", "Update verfügbar", "Nova versão", "Aggiornamento", "アップデートあり", "发现新版本");
        add("Update now", "Actualizar", "Update now", "Mettre à jour", "Aktualisieren", "Atualizar", "Aggiorna", "今すぐ更新", "立即更新");
        add("Downloading ", "Descargando ", "Downloading ", "Téléchargement ", "Lade ", "Baixando ", "Download ", "ダウンロード中 ", "正在下载 ");
        add("Allow app installs once, then tap Update again.",
            "Permite instalar apps una vez y pulsa Actualizar de nuevo.",
            "Allow app installs once, then tap Update again.",
            "Autorisez l'installation puis appuyez à nouveau.",
            "App-Installation erlauben und erneut tippen.",
            "Permita instalar apps e toque em Atualizar novamente.",
            "Consenti l'installazione e tocca di nuovo Aggiorna.",
            "提供元不明アプリの許可後、もう一度更新をタップしてください。",
            "请先允许安装应用，然后再点击更新。");
    }

    private static void add(String key, String es, String en, String fr, String de, String pt, String it, String ja, String zh) {
        DICT.put(key, new String[] { es, en, fr, de, pt, it, ja, zh });
    }

    private static int detectDeviceLang() {
        String lang = Locale.getDefault().getLanguage().toLowerCase(Locale.US);
        for (int i = 0; i < CODES.length; i++) {
            if (lang.startsWith(CODES[i])) return i;
        }
        return 1; // English default
    }

    public static void applySavedLang(String code) {
        if (code == null || code.isEmpty()) {
            langIdx = detectDeviceLang();
            return;
        }
        for (int i = 0; i < CODES.length; i++) {
            if (CODES[i].equalsIgnoreCase(code)) {
                langIdx = i;
                return;
            }
        }
        langIdx = detectDeviceLang();
    }

    public static String currentCode() { return CODES[langIdx]; }
    public static String currentLabel() { return LABELS[langIdx]; }

    public static String cycleNextCode() {
        langIdx = (langIdx + 1) % CODES.length;
        return CODES[langIdx];
    }

    public static String t(String es, String en) {
        String[] row = DICT.get(en);
        if (row != null && langIdx >= 0 && langIdx < row.length) return row[langIdx];
        return (langIdx == 0) ? es : en;
    }
}
