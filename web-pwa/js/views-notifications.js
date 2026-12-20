import {
  DEFAULT_NOTIFICATION_PREFS,
  NOTIFICATION_CATEGORIES,
  escHtml as esc,
  redactSensitiveText
} from "./offline-sync.js";

const PREF_FIELDS = [
  ["notifyTasks", "prefNotifyTasks", "সাধারণ কাজ ও অনুস্মারক", "Tasks & Reminders"],
  ["notifyDeadlines", "prefNotifyDeadlines", "রিপোর্ট জমাদানের সময়সীমা", "Report Deadlines"],
  ["notifyWorkflow", "prefNotifyWorkflow", "অনুমোদন ও সংশোধন স্ট্যাটাস", "Workflow & Approval Status"],
  ["notifyCertificates", "prefNotifyCertificates", "সার্টিফিকেট আবেদন ও ইস্যু", "Certificate Status Alerts"],
  ["notifyBackup", "prefNotifyBackup", "ব্যাকআপ ও পুনরুদ্ধার বিজ্ঞপ্তি", "Backup & Restore Alerts"],
  ["notifySync", "prefNotifySync", "অফলাইন সিঙ্ক ও কনফ্লিক্ট", "Sync & Conflict Notices"],
  ["notifyDocs", "prefNotifyDocs", "ডকুমেন্ট যাচাই ও QR", "Document & QR Updates"],
  ["notifyMaintenance", "prefNotifyMaintenance", "সিস্টেম নিরাপত্তা ও মেইনটেন্যান্স", "Security & System Maintenance"]
];

export function renderNotificationCenterView({ state }) {
  const bn = state.lang === "bn";
  const ui = state.notifUi || { categoryFilter: "ALL", unreadOnly: false };
  const all = Array.isArray(state.data.notifications) ? state.data.notifications : [];
  const unreadCount = all.filter((n) => !n.read).length;

  const filtered = all.filter((n) => {
    const cat = String(n.category || "TASK").toUpperCase();
    if (ui.categoryFilter !== "ALL" && cat !== ui.categoryFilter) return false;
    if (ui.unreadOnly && n.read) return false;
    return true;
  });

  const prefs = { ...DEFAULT_NOTIFICATION_PREFS, ...(state.profile || {}) };

  return `
    <div class="grid">
      <section class="card hero-banner">
        <div class="list-head" style="align-items:center;">
          <div>
            <h2 style="margin:0;color:#fff;">${bn ? "স্মার্ট বিজ্ঞপ্তি কেন্দ্র (Notification Center)" : "Smart Notification Center"}</h2>
            <p class="muted" style="margin:4px 0 0;">
              ${bn
                ? "সময়সীমা রিমাইন্ডার, রিপোর্ট অনুমোদন, সার্টিফিকেট স্ট্যাটাস ও নিরাপত্তা সতর্কতা"
                : "Submission reminders, workflow approval status, certificate updates, and security alerts"}
            </p>
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
            <span class="badge ${unreadCount > 0 ? "badge-warn" : "badge-success"}">${unreadCount} ${bn ? "অপঠিত" : "Unread"}</span>
            <button type="button" class="btn btn-gold btn-sm" id="btnMarkAllNotifRead" ${unreadCount === 0 ? "disabled" : ""}>
              ${bn ? "সব পঠিত চিহ্নিত করুন" : "Mark All Read"}
            </button>
          </div>
        </div>
      </section>

      <section class="card card-accent">
        <div class="list-head" style="align-items:center;">
          <h3 style="margin:0;">${bn ? `বিজ্ঞপ্তি তালিকা (${filtered.length}/${all.length})` : `Notifications (${filtered.length}/${all.length})`}</h3>
          <button type="button" class="chip ${ui.unreadOnly ? "active" : ""}" id="btnNotifUnreadToggle">
            ${bn ? "শুধু অপঠিত দেখান" : "Unread Only"}
          </button>
        </div>

        <div class="chip-row" style="margin-top:10px;">
          <button type="button" class="chip ${ui.categoryFilter === "ALL" ? "active" : ""}" data-notif-cat="ALL">
            ${bn ? "সকল ক্যাটাগরি" : "All"}
          </button>
          ${NOTIFICATION_CATEGORIES.map((cat) => `
            <button type="button" class="chip ${ui.categoryFilter === cat ? "active" : ""}" data-notif-cat="${cat}">${esc(cat)}</button>
          `).join("")}
        </div>

        ${filtered.length === 0
          ? `<p class="muted">${bn ? "নির্বাচিত ফিল্টারে কোনো বিজ্ঞপ্তি পাওয়া যায়নি।" : "No notifications match this filter."}</p>`
          : `<div class="grid">
              ${filtered.map((n) => `
                <div class="list-item ${!n.read ? "notif-unread" : ""}">
                  <div class="list-head">
                    <div>
                      <strong>${esc(redactSensitiveText(n.title || "Notification"))}</strong>
                      <div class="muted" style="margin-top:3px;">${esc(redactSensitiveText(n.body || ""))}</div>
                    </div>
                    <div style="display:flex;gap:6px;align-items:center;flex-wrap:wrap;">
                      <span class="badge ${!n.read ? "badge-warn" : ""}">${esc(n.category || "TASK")}</span>
                      <span class="badge ${n.read ? "badge-success" : "badge-warn"}">${n.read ? (bn ? "পঠিত" : "Read") : (bn ? "অপঠিত" : "Unread")}</span>
                      ${!n.read ? `<button type="button" class="btn btn-outline btn-sm" data-notif-read="${esc(n.id)}">${bn ? "পঠিত" : "Mark Read"}</button>` : ""}
                    </div>
                  </div>
                </div>
              `).join("")}
            </div>`}
      </section>

      <section class="card">
        <h3 style="margin-top:0;">${bn ? "বিজ্ঞপ্তি পছন্দসমূহ (Notification Preferences)" : "Notification Preferences"}</h3>
        <form id="notifPrefsForm" class="grid">
          <div class="form-grid">
            ${PREF_FIELDS.map(([key, elId, labelBn, labelEn]) => `
              <label class="list-item" style="flex-direction:row;align-items:center;justify-content:space-between;cursor:pointer;margin:0;">
                <span style="font-size:0.86rem;color:var(--text);">${esc(bn ? labelBn : labelEn)}</span>
                <input type="checkbox" id="${elId}" style="width:auto;" ${prefs[key] !== false ? "checked" : ""} />
              </label>
            `).join("")}
          </div>
          <div>
            <button type="submit" class="btn btn-primary btn-sm">${bn ? "পছন্দসমূহ সংরক্ষণ করুন" : "Save Preferences"}</button>
          </div>
        </form>
      </section>
    </div>
  `;
}
