import { escHtml as esc, isSafeOpenableHttpUrl } from "./offline-sync.js";

export function renderQrScannerView({ state }) {
  const bn = state.lang === "bn";
  const q = state.qrScannerUi || {
    manualText: "",
    result: null,
    showPassword: false,
    cameraActive: false,
    history: []
  };
  const r = q.result;
  const barcodeSupported = typeof window !== "undefined" && "BarcodeDetector" in window;

  let resultMarkup = "";
  if (r) {
    if (r.kind === "WIFI" && r.wifi) {
      const w = r.wifi;
      const pwShown = w.isOpenNetwork || !w.password
        ? (bn ? "পাসওয়ার্ড প্রয়োজন নেই (উন্মুক্ত)" : "No password required (Open)")
        : (q.showPassword ? w.password : "•".repeat(Math.min(16, Math.max(6, w.password.length))));
      resultMarkup = `
        <section class="card card-accent" id="webQrResultCard">
          <div class="list-head" style="align-items:center;">
            <span class="badge badge-success">${bn ? "ওয়াইফাই নেটওয়ার্ক তথ্য" : "Wi-Fi Network Details"}</span>
            <button type="button" class="btn btn-outline btn-sm" id="btnWebQrClearResult">${bn ? "মুছুন" : "Clear"}</button>
          </div>
          <div class="grid grid-2" style="margin-top:10px;">
            <div class="list-item">
              <span class="muted">${bn ? "ওয়াইফাই নাম (SSID)" : "Network Name (SSID)"}</span>
              <strong id="webQrWifiSsid">${esc(w.ssid || "(Unnamed)")}</strong>
            </div>
            <div class="list-item">
              <span class="muted">${bn ? "নিরাপত্তা ধরন" : "Security"}</span>
              <strong id="webQrWifiSec">${esc(w.isOpenNetwork ? (bn ? "উন্মুক্ত (nopass)" : "Open (nopass)") : w.securityType)}</strong>
            </div>
            <div class="list-item">
              <span class="muted">${bn ? "পাসওয়ার্ড" : "Password"}</span>
              <strong id="webQrWifiPass">${esc(pwShown)}</strong>
            </div>
            <div class="list-item">
              <span class="muted">${bn ? "লুকানো নেটওয়ার্ক" : "Hidden Network"}</span>
              <strong>${w.isHidden ? (bn ? "হ্যাঁ" : "Yes") : (bn ? "না" : "No")}</strong>
            </div>
          </div>
          ${w.password ? `
            <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:10px;">
              <button type="button" class="btn btn-outline btn-sm" id="btnWebQrTogglePw">${q.showPassword ? (bn ? "পাসওয়ার্ড লুকান" : "Hide Password") : (bn ? "পাসওয়ার্ড দেখান" : "Show Password")}</button>
              <button type="button" class="btn btn-primary btn-sm" id="btnWebQrCopyPw">${bn ? "পাসওয়ার্ড কপি" : "Copy Password"}</button>
              <button type="button" class="btn btn-outline btn-sm" id="btnWebQrCopySsid">${bn ? "SSID কপি" : "Copy SSID"}</button>
            </div>
          ` : ""}
        </section>
      `;
    } else if (r.urlDetails || r.verificationCode) {
      const u = r.urlDetails;
      const safeOpen = u && isSafeOpenableHttpUrl(u.url);
      resultMarkup = `
        <section class="card card-accent" id="webQrResultCard">
          <div class="list-head" style="align-items:center;">
            <span class="badge badge-success">${r.verificationCode ? (bn ? "E-Register যাচাইকরণ QR" : "E-Register Verification QR") : (bn ? "ওয়েবসাইট / পাবলিক QR তথ্য" : "Website / Public QR Details")}</span>
            <button type="button" class="btn btn-outline btn-sm" id="btnWebQrClearResult">${bn ? "মুছুন" : "Clear"}</button>
          </div>
          ${u ? `
            <div class="grid grid-2" style="margin-top:10px;">
              <div class="list-item"><span class="muted">${bn ? "ডোমেইন / হোস্ট" : "Host"}</span><strong>${esc(u.host)}</strong></div>
              <div class="list-item"><span class="muted">${bn ? "প্রোটোকল" : "Security"}</span><strong>${u.isHttps ? "HTTPS Secure" : "HTTP (Unencrypted)"}</strong></div>
            </div>
            <div class="list-item" style="margin-top:8px;">
              <span class="muted">${bn ? "সম্পূর্ণ URL" : "Full URL"}</span>
              <strong style="word-break:break-all;">${esc(u.url)}</strong>
            </div>
          ` : ""}
          ${r.verificationCode ? `
            <div class="list-item" style="margin-top:8px;">
              <span class="muted">${bn ? "ভেরিফিকেশন কোড" : "Verification Code"}</span>
              <strong>${esc(r.verificationCode)}</strong>
            </div>
          ` : ""}
          <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:10px;">
            ${safeOpen ? `<a class="btn btn-primary btn-sm" href="${esc(u.url)}" target="_blank" rel="noopener noreferrer">${bn ? "ওয়েবসাইট খুলুন" : "Open Website"}</a>` : ""}
            ${u ? `<button type="button" class="btn btn-outline btn-sm" id="btnWebQrCopyUrl">${bn ? "লিংক কপি" : "Copy URL"}</button>` : ""}
            ${r.verificationCode ? `<a class="btn btn-gold btn-sm" href="/verify.html?code=${encodeURIComponent(r.verificationCode)}" target="_blank" rel="noopener noreferrer">${bn ? "E-Register যাচাই করুন" : "Verify in E-Register"}</a>` : ""}
          </div>
        </section>
      `;
    } else {
      resultMarkup = `
        <section class="card card-accent" id="webQrResultCard">
          <div class="list-head" style="align-items:center;">
            <span class="badge">${esc(r.kind)}</span>
            <button type="button" class="btn btn-outline btn-sm" id="btnWebQrClearResult">${bn ? "মুছুন" : "Clear"}</button>
          </div>
          ${r.email ? `<div class="list-item" style="margin-top:8px;"><span class="muted">Email</span><strong>${esc(r.email)}</strong></div>` : ""}
          ${r.phone ? `<div class="list-item" style="margin-top:8px;"><span class="muted">Phone</span><strong>${esc(r.phone)}</strong></div>` : ""}
          <div class="list-item" style="margin-top:8px;">
            <span class="muted">${bn ? "মূল তথ্য (Raw Payload)" : "Decoded Payload"}</span>
            <strong style="word-break:break-all;">${esc(r.rawText)}</strong>
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:10px;">
            <button type="button" class="btn btn-outline btn-sm" id="btnWebQrCopyRaw">${bn ? "তথ্য কপি করুন" : "Copy Text"}</button>
          </div>
        </section>
      `;
    }
  }

  return `
    <div class="grid">
      <section class="card card-accent" id="webQrScannerCard">
        <div class="list-head" style="align-items:center;">
          <div>
            <h2 style="margin:0;">${bn ? "স্মার্ট কিউআর কোড স্ক্যানার (Wi-Fi ও ওয়েবসাইট)" : "Smart QR Code Scanner (Wi-Fi & Public URL)"}</h2>
            <p class="muted" style="margin:4px 0 0;">${bn
              ? "ক্যামেরা, QR ছবি আপলোড বা পেলোড টেক্সট থেকে ওয়াইফাই নাম/পাসওয়ার্ড এবং ওয়েবসাইট / পাবলিক QR তথ্য বের করুন।"
              : "Scan via camera, upload a QR image, or paste QR payload text to extract Wi-Fi SSID/password and website/public URL details."
            }</p>
          </div>
          <button type="button" class="btn btn-outline btn-sm" id="btnWebQrBackToAdmin">${bn ? "অ্যাডমিন / সেটিংস" : "Back to Settings"}</button>
        </div>

        <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:12px;">
          <button type="button" class="btn btn-primary btn-sm" id="btnWebQrStartCamera" ${!barcodeSupported ? "disabled" : ""}>
            ${q.cameraActive ? (bn ? "ক্যামেরা বন্ধ করুন" : "Stop Camera") : (bn ? "লাইভ ক্যামেরা স্ক্যান" : "Start Camera Scan")}
          </button>
          <label class="btn btn-outline btn-sm" for="inputWebQrImageFile" style="cursor:pointer;">
            ${bn ? "QR ছবি আপলোড ও স্ক্যান" : "Upload QR Image"}
            <input id="inputWebQrImageFile" type="file" accept="image/*" style="display:none;" />
          </label>
        </div>

        ${!barcodeSupported ? `<p class="muted" style="margin-top:8px;">${bn ? "এই ব্রাউজারে নেটিভ BarcodeDetector সক্রিয় নয়; নির্ভুল ফলাফলের জন্য Android অ্যাপের ক্যামেরা স্ক্যানার ব্যবহার করুন অথবা নিচে QR কোড টেক্সট পেস্ট করুন।" : "Browser BarcodeDetector API is unavailable here; use the Android app live camera scanner or paste QR text below."}</p>` : ""}

        ${q.cameraActive ? `
          <div style="margin-top:10px;">
            <video id="webQrCameraVideo" autoplay playsinline muted style="width:100%;max-height:280px;border-radius:12px;background:#0f172a;object-fit:cover;"></video>
          </div>
        ` : ""}

        <form id="webQrManualForm" class="grid" style="margin-top:12px;">
          <div>
            <label for="inputWebQrPayload">${bn ? "QR কোড টেক্সট বিশ্লেষণ (WIFI:S:... / https://...)" : "Decode QR Payload Text"}</label>
            <input id="inputWebQrPayload" value="${esc(q.manualText || "")}" placeholder="WIFI:T:WPA;S:OfficeNet;P:Secret123;; or https://example.com" />
          </div>
          <div>
            <button type="submit" class="btn btn-gold btn-sm">${bn ? "বিশ্লেষণ ও তথ্য বের করুন" : "Decode & Show Details"}</button>
          </div>
        </form>
      </section>

      ${resultMarkup}
    </div>
  `;
}
