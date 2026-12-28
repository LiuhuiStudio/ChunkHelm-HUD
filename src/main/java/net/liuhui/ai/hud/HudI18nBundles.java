package net.liuhui.ai.hud;

import java.util.*;

/**
 * 10-Language Fixed UI Bundles for ChunkHelm Companion HUD v5.7.4 (zero Minecraft imports).
 * Supported locales: en, zh, zh_tw, ja, ko, de, fr, es, pt_br, ru.
 * Every character is strictly BMP (<= U+FFFF) and verified against the Dear ImGui 9-script font atlas.
 */
public final class HudI18nBundles {

    public static final List<String> SUPPORTED_LANGS = List.of(
            "en", "zh", "zh_tw", "ja", "ko", "de", "fr", "es", "pt_br", "ru"
    );

    private static final Map<String, Map<String, String>> BUNDLES = buildBundles();
    private static final Map<String, String> EN_TEXT_TO_KEY = buildReverseEnglishIndex(BUNDLES.get("en"));

    private HudI18nBundles() {}

    public static Map<String, Map<String, String>> allBundles() {
        return BUNDLES;
    }

    public static Map<String, String> bundle(String langCode) {
        if (langCode == null) return BUNDLES.get("en");
        Map<String, String> found = BUNDLES.get(langCode.toLowerCase(Locale.ROOT));
        return found != null ? found : BUNDLES.get("en");
    }

    public static Set<String> allKeys() {
        return BUNDLES.get("en").keySet();
    }

    public static String get(String langCode, String key) {
        if (key == null) return "";
        Map<String, String> b = bundle(langCode);
        String val = b.get(key);
        if (val != null && !val.isEmpty()) return val;
        String en = BUNDLES.get("en").get(key);
        return en != null ? en : key;
    }

    /** Looks up a localized string by its exact English UI text (used by {@link HudI18n#t(String, String)}). */
    public static String lookupByEnglish(String langCode, String enText) {
        if (enText == null || langCode == null) return null;
        String key = EN_TEXT_TO_KEY.get(enText);
        if (key == null) return null;
        Map<String, String> b = BUNDLES.get(langCode.toLowerCase(Locale.ROOT));
        if (b == null) return null;
        String val = b.get(key);
        return (val != null && !val.isEmpty()) ? val : null;
    }

    private static Map<String, String> buildReverseEnglishIndex(Map<String, String> enMap) {
        Map<String, String> rev = new HashMap<>();
        if (enMap != null) {
            for (Map.Entry<String, String> e : enMap.entrySet()) {
                rev.putIfAbsent(e.getValue(), e.getKey());
            }
        }
        return Collections.unmodifiableMap(rev);
    }

    private static Map<String, Map<String, String>> buildBundles() {
        Map<String, LinkedHashMap<String, String>> m = new LinkedHashMap<>();
        for (String lang : SUPPORTED_LANGS) {
            m.put(lang, new LinkedHashMap<>());
        }

        // --- Brand, Personas & Agents ([OBS-P3-01]) ---
        add(m, "brand.title",
                "ChunkHelm", "ChunkHelm · 流徽助手", "ChunkHelm · 助手", "ChunkHelm", "ChunkHelm",
                "ChunkHelm", "ChunkHelm", "ChunkHelm", "ChunkHelm", "ChunkHelm");
        add(m, "persona.default_badge",
                "✦ ChunkHelm", "✦ ChunkHelm 助手", "✦ ChunkHelm 助手", "✦ ChunkHelm", "✦ ChunkHelm",
                "✦ ChunkHelm", "✦ ChunkHelm", "✦ ChunkHelm", "✦ ChunkHelm", "✦ ChunkHelm");
        add(m, "persona.system",
                "System", "系统提示", "系統提示", "システム", "시스템",
                "System", "Système", "Sistema", "Sistema", "Система");
        add(m, "agent.default_name",
                "ChunkHelm Agent", "ChunkHelm 驻守代理", "ChunkHelm 駐守代理", "ChunkHelm エージェント", "ChunkHelm 에이전트",
                "ChunkHelm-Agent", "Agent ChunkHelm", "Agente ChunkHelm", "Agente ChunkHelm", "Агент ChunkHelm");

        // --- Workspace Modes & Tabs ---
        add(m, "mode.chat",
                "Chat", "对话", "對話", "チャット", "채팅",
                "Chat", "Discussion", "Chat", "Chat", "Чат");
        add(m, "mode.agent",
                "Personal Agent", "私人代理", "私人代理", "個人エージェント", "개인 에이전트",
                "Persönlicher Agent", "Agent personnel", "Agente personal", "Agente pessoal", "Личный агент");
        add(m, "mode.harness",
                "Ops Harness", "工程台", "工程台", "運用ハーネス", "운영 하네스",
                "Ops-Harness", "Atelier Ops", "Panel Ops", "Painel Ops", "Панель Ops");
        add(m, "mode.ephemeral",
                "Ephemeral", "无痕会话", "無痕會話", "一時セッション", "임시 세션",
                "Temporär", "Éphémère", "Efímero", "Efêmero", "Временный");
        add(m, "mode.short.agent",
                "Agent", "代理", "代理", "エージェント", "에이전트",
                "Agent", "Agent", "Agente", "Agente", "Агент");
        add(m, "mode.short.ephemeral",
                "Ephemeral", "无痕", "無痕", "一時", "임시",
                "Temporär", "Éphémère", "Efímero", "Efêmero", "Врем.");
        add(m, "tab.overview",
                "Overview", "总览", "總覽", "概要", "개요",
                "Übersicht", "Aperçu", "Resumen", "Visão geral", "Обзор");
        add(m, "tab.steps",
                "Steps", "步骤", "步驟", "手順", "단계",
                "Schritte", "Étapes", "Pasos", "Etapas", "Шаги");
        add(m, "tab.artifacts",
                "Artifacts", "产物", "產物", "成果物", "결과물",
                "Artefakte", "Artefacts", "Artefactos", "Artefatos", "Артефакты");
        add(m, "tab.tasks",
                "Tasks", "任务", "任務", "タスク", "작업",
                "Aufgaben", "Tâches", "Tareas", "Tarefas", "Задачи");
        add(m, "tab.memory",
                "Memory", "记忆", "記憶", "メモリ", "기억",
                "Speicher", "Mémoire", "Memoria", "Memória", "Память");
        add(m, "tab.inbox",
                "Inbox", "收件箱", "收件匣", "受信箱", "받은함",
                "Posteingang", "Boîte de réception", "Bandeja", "Caixa de entrada", "Входящие");

        // --- Thinking, Roles, Worlds & Plots ---
        add(m, "thinking.auto",
                "Auto", "自动", "自動", "自動", "자동",
                "Auto", "Auto", "Auto", "Auto", "Авто");
        add(m, "thinking.low",
                "Low", "低", "低", "低", "낮음",
                "Niedrig", "Faible", "Bajo", "Baixo", "Низкий");
        add(m, "thinking.medium",
                "Medium", "中", "中", "中", "보통",
                "Mittel", "Moyen", "Medio", "Médio", "Средний");
        add(m, "thinking.high",
                "High", "高", "高", "高", "높음",
                "Hoch", "Élevé", "Alto", "Alto", "Высокий");
        add(m, "thinking.xhigh",
                "XHigh", "极高", "極高", "最高", "최고",
                "Sehr hoch", "Très élevé", "Muy alto", "Muito alto", "Макс.");
        add(m, "thinking.fixed",
                "Fixed", "固定", "固定", "固定", "고정",
                "Fest", "Fixe", "Fijo", "Fixo", "Фикс.");
        add(m, "model.default_badge",
                "Auto · Low", "自动 · 低", "自動 · 低", "自動 · 低", "자동 · 낮음",
                "Auto · Niedrig", "Auto · Faible", "Auto · Bajo", "Auto · Baixo", "Авто · Низкий");

        add(m, "role.player",
                "Player", "玩家", "玩家", "プレイヤー", "플레이어",
                "Spieler", "Joueur", "Jugador", "Jogador", "Игрок");
        add(m, "role.junior_builder",
                "Junior Builder", "初级建筑师", "初級建築師", "初級ビルダー", "초급 빌더",
                "Junior-Bauer", "Constructeur Junior", "Constructor Junior", "Construtor Júnior", "Младший строитель");
        add(m, "role.senior_builder",
                "Senior Builder", "高级建筑师", "高級建築師", "上級ビルダー", "고급 빌더",
                "Senior-Bauer", "Constructeur Senior", "Constructor Senior", "Construtor Sênior", "Старший строитель");
        add(m, "role.admin",
                "Admin", "管理员", "管理員", "管理者", "관리자",
                "Admin", "Admin", "Admin", "Admin", "Админ");
        add(m, "role.owner",
                "Owner", "服主", "服主", "オーナー", "서버장",
                "Besitzer", "Propriétaire", "Propietario", "Dono", "Владелец");

        add(m, "world.unknown",
                "Unknown World", "未知世界", "未知世界", "不明なワールド", "알 수 없는 월드",
                "Unbekannte Welt", "Monde inconnu", "Mundo desconocido", "Mundo desconhecido", "Неизвестный мир");
        add(m, "world.overworld",
                "Overworld", "主世界", "主世界", "オーバーワールド", "오버월드",
                "Oberwelt", "Surface", "Superficie", "Mundo Normal", "Обычный мир");
        add(m, "world.nether",
                "The Nether", "下界", "地獄", "ネザー", "네더",
                "Nether", "Nether", "Nether", "Nether", "Незер");
        add(m, "world.end",
                "The End", "末地", "終界", "ジ・エンド", "엔드",
                "Das Ende", "L'End", "El End", "O Fim", "Энд");
        add(m, "plot.unclaimed",
                "Unclaimed", "无保护区", "無保護區", "未保護", "미보호",
                "Unbeansprucht", "Non protégé", "Sin reclamar", "Sem proteção", "Свободно");

        // --- Settings Panel & Controls ---
        add(m, "settings.title",
                "Settings", "设置", "設定", "設定", "설정",
                "Einstellungen", "Paramètres", "Ajustes", "Configurações", "Настройки");
        add(m, "settings.language",
                "Language:", "界面语言:", "介面語言:", "言語:", "언어:",
                "Sprache:", "Langue :", "Idioma:", "Idioma:", "Язык:");
        add(m, "settings.language_short",
                "Language", "界面语言", "介面語言", "言語", "언어",
                "Sprache", "Langue", "Idioma", "Idioma", "Язык");
        add(m, "settings.ui_scale",
                "UI Scale", "界面缩放", "介面縮放", "UI スケール", "UI 배율",
                "UI-Skalierung", "Échelle UI", "Escala UI", "Escala UI", "Масштаб UI");
        add(m, "settings.sound",
                "Sound Effects", "提示音效", "提示音效", "効果音", "효과음",
                "Soundeffekte", "Effets sonores", "Sonidos", "Efeitos sonoros", "Звуки");
        add(m, "settings.auto_fallback",
                "429 Auto-Fallback: ", "429 自动切模: ", "429 自動切模: ", "429 自動切替: ", "429 자동 전환: ",
                "429 Auto-Fallback: ", "Secours 429 : ", "Respaldo 429: ", "Fallback 429: ", "Автоперекл. 429: ");
        add(m, "settings.auto_fallback_short",
                "429 Auto-Fallback", "429 自动切模", "429 自動切模", "429 自動切替", "429 자동 전환",
                "429 Auto-Fallback", "Secours 429", "Respaldo 429", "Fallback 429", "Автоперекл. 429");
        add(m, "settings.ui_engine",
                "UI Engine: ", "UI 引擎: ", "UI 引擎: ", "UI エンジン: ", "UI 엔진: ",
                "UI-Engine: ", "Moteur UI : ", "Motor UI: ", "Motor UI: ", "Движок UI: ");
        add(m, "settings.engine_imgui",
                "ImGui Desktop Studio", "ImGui V5 桌面级", "ImGui 桌面級", "ImGui デスクトップ", "ImGui 데스크톱",
                "ImGui Desktop-Studio", "ImGui Studio", "ImGui Escritorio", "ImGui Desktop", "ImGui Студия");
        add(m, "settings.engine_classic",
                "Classic Fallback", "经典回退", "經典回退", "クラシック表示", "클래식 모드",
                "Klassische Ansicht", "Mode classique", "Modo clásico", "Modo clássico", "Классический");
        add(m, "settings.switch_imgui",
                "✦ Switch to ImGui Studio", "✦ 切回桌面级 ImGui 工作室", "✦ 切回桌面級 ImGui 工作室", "✦ ImGui スタジオへ切替", "✦ ImGui 스튜디오로 전환",
                "✦ Zu ImGui Studio wechseln", "✦ Passer à ImGui Studio", "✦ Cambiar a ImGui Studio", "✦ Mudar para ImGui Studio", "✦ В ImGui Студию");
        add(m, "settings.on",
                "On", "开", "開", "オン", "켜짐",
                "Ein", "Activé", "Sí", "Ligado", "Вкл");
        add(m, "settings.off",
                "Off", "关", "關", "オフ", "꺼짐",
                "Aus", "Désactivé", "No", "Desligado", "Выкл");
        add(m, "settings.avatar_hint",
                "Custom Agent Avatar (.png/.jpg <=2MB):", "Agent 自定义头像 (.png/.jpg <=2MB):", "Agent 自訂頭像 (.png/.jpg <=2MB):",
                "カスタムアイコン (.png/.jpg <=2MB):", "사용자 지정 아바타 (.png/.jpg <=2MB):",
                "Eigener Agent-Avatar (.png/.jpg <=2MB):", "Avatar d'agent (.png/.jpg <=2Mo) :",
                "Avatar del agente (.png/.jpg <=2MB):", "Avatar do agente (.png/.jpg <=2MB):",
                "Аватар агента (.png/.jpg <=2МБ):");
        add(m, "settings.apply_avatar",
                "Apply Avatar", "应用头像", "套用頭像", "アイコン適用", "아바타 적용",
                "Avatar anwenden", "Appliquer avatar", "Aplicar avatar", "Aplicar avatar", "Применить");
        add(m, "settings.reset_avatar",
                "Reset Avatar", "恢复默认头像", "恢復預設頭像", "既定に戻す", "기본 아바타",
                "Avatar zurücksetzen", "Réinitialiser", "Restablecer avatar", "Redefinir avatar", "Сбросить аватар");
        add(m, "settings.reset_scale",
                "Reset Scale", "重置缩放", "重設縮放", "倍率をリセット", "배율 초기화",
                "Skalierung zurücksetzen", "Réinitialiser l'échelle", "Restablecer escala", "Redefinir escala", "Сбросить масштаб");
        add(m, "settings.close",
                "Close", "关闭", "關閉", "閉じる", "닫기",
                "Schließen", "Fermer", "Cerrar", "Fechar", "Закрыть");

        // --- Common HUD Actions, Cards & Status Notices ---
        add(m, "action.new_chat",
                "New Chat", "新建对话", "新增對話", "新しいチャット", "새 대화",
                "Neuer Chat", "Nouveau chat", "Nuevo chat", "Novo chat", "Новый чат");
        add(m, "action.export_md",
                "Export .md", "导出 .md", "匯出 .md", ".md 書き出し", ".md 내보내기",
                "Export .md", "Exporter .md", "Exportar .md", "Exportar .md", "Экспорт .md");
        add(m, "action.send",
                "Send", "发送", "傳送", "送信", "전송",
                "Senden", "Envoyer", "Enviar", "Enviar", "Отправить");
        add(m, "action.stop",
                "Stop", "停止", "停止", "停止", "중지",
                "Stopp", "Arrêter", "Detener", "Parar", "Стоп");
        add(m, "action.copy",
                "Copy", "复制", "複製", "コピー", "복사",
                "Kopieren", "Copier", "Copiar", "Copiar", "Копировать");
        add(m, "action.retry",
                "Retry", "重试", "重試", "再試行", "다시 시도",
                "Erneut", "Réessayer", "Reintentar", "Tentar novamente", "Повторить");
        add(m, "action.approve",
                "Approve", "批准", "批准", "承認", "승인",
                "Genehmigen", "Approuver", "Aprobar", "Aprovar", "Одобрить");
        add(m, "action.cancel",
                "Cancel", "取消", "取消", "キャンセル", "취소",
                "Abbrechen", "Annuler", "Cancelar", "Cancelar", "Отмена");
        add(m, "action.delete",
                "Delete", "删除", "刪除", "削除", "삭제",
                "Löschen", "Supprimer", "Eliminar", "Excluir", "Удалить");
        add(m, "action.approve_handoff",
                "Approve handoff", "同意移交", "同意移交", "引き継ぎを承認", "인계 승인",
                "Übergabe genehmigen", "Approuver le transfert", "Aprobar traspaso", "Aprovar transferência", "Одобрить передачу");

        add(m, "step.thinking",
                "Thinking", "思考", "思考", "思考", "사고",
                "Denken", "Réflexion", "Pensando", "Pensando", "Размышление");
        add(m, "step.search",
                "Search", "检索", "檢索", "検索", "검색",
                "Suche", "Recherche", "Búsqueda", "Busca", "Поиск");
        add(m, "step.tool",
                "Tool", "工具", "工具", "ツール", "도구",
                "Tool", "Outil", "Herramienta", "Ferramenta", "Инструмент");
        add(m, "step.subagent",
                "Sub-Agent", "子代理", "子代理", "サブエージェント", "서브 에이전트",
                "Sub-Agent", "Sous-agent", "Subagente", "Subagente", "Субагент");

        add(m, "status.paused",
                "Paused", "已暂停", "已暫停", "一時停止中", "일시 중지됨",
                "Pausiert", "En pause", "En pausa", "Pausado", "На паузе");
        add(m, "status.now",
                "now", "刚刚", "剛剛", "たった今", "방금",
                "jetzt", "à l'instant", "ahora", "agora", "сейчас");
        add(m, "status.notice_tag",
                "[Notice]", "[提示]", "[提示]", "[通知]", "[알림]",
                "[Hinweis]", "[Avis]", "[Aviso]", "[Aviso]", "[Уведомление]");
        add(m, "status.agent_reminder",
                "Agent Reminder", "代理提醒", "代理提醒", "エージェント通知", "에이전트 알림",
                "Agent-Erinnerung", "Rappel de l'agent", "Recordatorio del agente", "Lembrete do agente", "Напоминание агента");
        add(m, "status.task_synced",
                "Scheduled task synced", "定时任务已同步", "定時任務已同步", "スケジュールを同期しました", "예약 작업이 동기화되었습니다",
                "Geplante Aufgabe synchronisiert", "Tâche planifiée synchronisée", "Tarea programada sincronizada", "Tarefa agendada sincronizada", "Задача синхронизирована");
        add(m, "status.action_failed",
                "Action failed", "操作失败", "操作失敗", "操作に失敗しました", "작업 실패",
                "Aktion fehlgeschlagen", "Échec de l'action", "Error en la acción", "Falha na ação", "Ошибка действия");
        add(m, "status.avatar_updated",
                "✓ Updated custom Agent avatar", "✓ 已更新个人 Agent 自定义头像", "✓ 已更新個人 Agent 自訂頭像",
                "✓ カスタムアイコンを更新しました", "✓ 사용자 지정 아바타가 업데이트되었습니다",
                "✓ Eigener Agent-Avatar aktualisiert", "✓ Avatar d'agent mis à jour",
                "✓ Avatar del agente actualizado", "✓ Avatar do agente atualizado",
                "✓ Аватар агента обновлён");
        add(m, "status.avatar_reset",
                "✓ Restored default Agent avatar", "✓ 已恢复 Agent 默认矢量头像", "✓ 已恢復 Agent 預設向量頭像",
                "✓ 既定アイコンに戻しました", "✓ 기본 아바타로 복원되었습니다",
                "✓ Standard-Avatar wiederhergestellt", "✓ Avatar par défaut restauré",
                "✓ Avatar predeterminado restaurado", "✓ Avatar padrão restaurado",
                "✓ Стандартный аватар восстановлен");
        add(m, "status.load_failed",
                "Load failed", "加载失败", "載入失敗", "読み込みに失敗しました", "불러오기 실패",
                "Laden fehlgeschlagen", "Échec du chargement", "Error al cargar", "Falha ao carregar", "Ошибка загрузки");
        add(m, "status.mini_pinned",
                "Mini monitor pinned (visible when HUD is closed)", "已固定迷你监控窗（关闭 HUD 后可见）", "已固定迷你監控窗（關閉 HUD 後可見）",
                "ミニモニターを固定しました（HUD 終了後も表示）", "미니 모니터 고정됨(HUD 닫힘 시 표시)",
                "Mini-Monitor angeheftet (auch bei geschlossenem HUD sichtbar)", "Mini-moniteur épinglé (visible HUD fermé)",
                "Mini monitor fijado (visible al cerrar el HUD)", "Mini monitor fixado (visível com HUD fechado)",
                "Мини-монитор закреплён (виден при закрытом HUD)");
        add(m, "status.mini_unpinned",
                "Mini monitor unpinned", "已取消固定迷你监控窗", "已取消固定迷你監控窗",
                "ミニモニターの固定を解除しました", "미니 모니터 고정 해제됨",
                "Mini-Monitor gelöst", "Mini-moniteur détaché",
                "Mini monitor desfijado", "Mini monitor desafixado",
                "Мини-монитор откреплён");
        add(m, "status.tps_watchdog",
                "TPS < %.1f for %ds", "TPS < %.1f 持续 %ds", "TPS < %.1f 持續 %ds",
                "TPS < %.1f が %d秒継続", "TPS < %.1f (%d초 지속)",
                "TPS < %.1f für %ds", "TPS < %.1f pendant %ds",
                "TPS < %.1f durante %ds", "TPS < %.1f por %ds",
                "TPS < %.1f в течение %dс");

        Map<String, Map<String, String>> out = new LinkedHashMap<>();
        for (Map.Entry<String, LinkedHashMap<String, String>> e : m.entrySet()) {
            out.put(e.getKey(), Collections.unmodifiableMap(e.getValue()));
        }
        return Collections.unmodifiableMap(out);
    }

    private static void add(
            Map<String, LinkedHashMap<String, String>> m,
            String key,
            String en, String zh, String zhTw, String ja, String ko,
            String de, String fr, String es, String ptBr, String ru
    ) {
        m.get("en").put(key, en);
        m.get("zh").put(key, zh);
        m.get("zh_tw").put(key, zhTw);
        m.get("ja").put(key, ja);
        m.get("ko").put(key, ko);
        m.get("de").put(key, de);
        m.get("fr").put(key, fr);
        m.get("es").put(key, es);
        m.get("pt_br").put(key, ptBr);
        m.get("ru").put(key, ru);
    }
}
