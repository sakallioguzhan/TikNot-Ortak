// TikNot Ortak — iPhone Ana Ekran Widget'ı (Scriptable)
// Aşağıdaki 5 alanı kendi bilgilerinle doldur:

const SUPABASE_URL = "https://PROJE_ID.supabase.co";
const SUPABASE_ANON_KEY = "BURAYA_ANON_KEY_YAPISTIR";
const ROOM_CODE = "evimiz-2026-x9k2";
const MY_ROLE = "B"; // Eşin için "B", kendin için "A"
const PWA_URL = "https://KULLANICI_ADIN.github.io/REPO_ADIN/pwa/";

async function fetchActiveTasks() {
  const endpoint =
    `${SUPABASE_URL.replace(/\/$/, "")}/rest/v1/shared_tasks` +
    `?room_code=eq.${encodeURIComponent(ROOM_CODE)}` +
    `&deleted=eq.false&is_done=eq.false` +
    `&order=reminder_time_millis.asc.nullslast,updated_at.desc&limit=12`;

  const req = new Request(endpoint);
  req.headers = {
    apikey: SUPABASE_ANON_KEY,
    Authorization: `Bearer ${SUPABASE_ANON_KEY}`,
    "x-room-code": ROOM_CODE,
  };
  const all = await req.loadJSON();
  if (!Array.isArray(all)) return [];
  return all.filter((t) => t.assignee === MY_ROLE || t.assignee === "BOTH");
}

function formatTime(ms) {
  if (!ms) return "";
  const d = new Date(ms);
  const dd = String(d.getDate()).padStart(2, "0");
  const mm = String(d.getMonth() + 1).padStart(2, "0");
  const hh = String(d.getHours()).padStart(2, "0");
  const min = String(d.getMinutes()).padStart(2, "0");
  return `${dd}.${mm} ${hh}:${min}`;
}

function assigneeTag(code) {
  if (code === "BOTH") return "İkimiz";
  return code === MY_ROLE ? "Bana" : "Eşime";
}

async function createWidget() {
  const widget = new ListWidget();
  widget.backgroundColor = Color.dynamic(new Color("#F8FAFC"), new Color("#0F172A"));
  widget.setPadding(14, 16, 14, 16);
  widget.url = PWA_URL;

  let tasks = [];
  let errorText = null;
  try {
    tasks = await fetchActiveTasks();
  } catch (e) {
    errorText = "Bağlantı hatası";
  }

  const header = widget.addStack();
  header.layoutHorizontally();
  header.centerAlignContent();

  const title = header.addText(`TikNot Ortak (${tasks.length})`);
  title.font = Font.boldSystemFont(15);
  title.textColor = Color.dynamic(new Color("#0F172A"), new Color("#F8FAFC"));

  header.addSpacer();

  const plus = header.addText("+ Aç");
  plus.font = Font.semiboldSystemFont(12);
  plus.textColor = new Color("#0F766E");

  widget.addSpacer(8);

  if (errorText) {
    const err = widget.addText(errorText);
    err.font = Font.systemFont(13);
    err.textColor = Color.red();
    return widget;
  }

  if (tasks.length === 0) {
    widget.addSpacer();
    const empty = widget.addText("Aktif görev yok ✓");
    empty.font = Font.mediumSystemFont(14);
    empty.textColor = Color.gray();
    empty.centerAlignText();
    widget.addSpacer();
    return widget;
  }

  const visible = tasks.slice(0, 5);
  for (const item of visible) {
    const row = widget.addStack();
    row.layoutHorizontally();
    row.centerAlignContent();
    row.spacing = 6;

    const bullet = row.addText("○");
    bullet.font = Font.boldSystemFont(14);
    bullet.textColor = new Color("#0D9488");

    const label = row.addText(item.title);
    label.font = Font.mediumSystemFont(13);
    label.textColor = Color.dynamic(new Color("#1E293B"), new Color("#E2E8F0"));
    label.lineLimit = 1;

    row.addSpacer();

    const meta = item.reminder_time_millis
      ? formatTime(item.reminder_time_millis)
      : assigneeTag(item.assignee);
    const metaTxt = row.addText(meta);
    metaTxt.font = Font.systemFont(11);
    metaTxt.textColor = Color.gray();

    widget.addSpacer(5);
  }

  if (tasks.length > visible.length) {
    const more = widget.addText(`+${tasks.length - visible.length} madde daha...`);
    more.font = Font.systemFont(11);
    more.textColor = Color.gray();
  }

  return widget;
}

const widget = await createWidget();
if (config.runsInWidget) {
  Script.setWidget(widget);
} else {
  await widget.presentMedium();
}
Script.complete();
