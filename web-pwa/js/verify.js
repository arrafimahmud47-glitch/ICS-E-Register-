import { lookupCertificateVerificationWeb, lookupPublicVerificationWeb } from "/js/firebase-client.js";
import { computeSha256Hex, verifyCertificateReceiptIntegrity, verifyReceiptIntegrity } from "/js/offline-sync.js";

const codeEl = document.getElementById("verifyCodeInput");
const hashEl = document.getElementById("verifyHashInput");
const fileEl = document.getElementById("verifyFileInput");
const resultEl = document.getElementById("verifyResult");

if (fileEl) {
  fileEl.addEventListener("change", async () => {
    const f = fileEl.files?.[0];
    if (!f) return;
    const buf = await f.arrayBuffer();
    hashEl.value = await computeSha256Hex(buf);
  });
}

function esc(v) {
  return String(v ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

async function runLookup() {
  const code = codeEl.value.trim();
  const expectedHash = hashEl.value.trim();
  if (!code) return;
  resultEl.style.display = "flex";
  resultEl.innerHTML = "<span class='muted'>Checking registry...</span>";
  try {
    if (code.toUpperCase().startsWith("CERT_")) {
      const certReceipt = await lookupCertificateVerificationWeb(code);
      const verdict = verifyCertificateReceiptIntegrity(certReceipt);
      const badgeClass = verdict.valid ? "badge-success" : "badge-danger";
      resultEl.innerHTML = `
        <div class="list-head">
          <strong>${esc(verdict.messageBn)}</strong>
          <span class="badge ${badgeClass}">${esc(verdict.status)}</span>
        </div>
        <div class="muted">${esc(verdict.messageEn)}</div>
        ${certReceipt ? `
          <div style="margin-top:8px;font-size:0.88rem;">
            <div><strong>Title:</strong> ${esc(certReceipt.title)}</div>
            <div><strong>Certificate No:</strong> ${esc(certReceipt.certificateNumber)} • <strong>Category:</strong> ${esc(certReceipt.category)}</div>
            <div><strong>Recipient:</strong> ${esc(certReceipt.recipientLabel)} • <strong>Issue Date:</strong> ${esc(certReceipt.issuingDate)}</div>
            <div style="font-family:monospace;font-size:0.76rem;word-break:break-all;"><strong>SHA-256:</strong> ${esc(certReceipt.sha256Digest || "N/A")}</div>
          </div>
        ` : ""}
      `;
      return;
    }

    const receipt = await lookupPublicVerificationWeb(code);
    const verdict = verifyReceiptIntegrity(receipt, expectedHash);
    const badgeClass = verdict.valid ? "badge-success" : "badge-danger";
    resultEl.innerHTML = `
      <div class="list-head">
        <strong>${esc(verdict.messageBn)}</strong>
        <span class="badge ${badgeClass}">${esc(verdict.status)}</span>
      </div>
      <div class="muted">${esc(verdict.messageEn)}</div>
      ${receipt ? `
        <div style="margin-top:8px;font-size:0.88rem;">
          <div><strong>Title:</strong> ${esc(receipt.publicTitle)}</div>
          <div><strong>Document ID:</strong> ${esc(receipt.documentId)} • <strong>Version:</strong> ${esc(receipt.docVersion)}</div>
          <div><strong>Approval Status:</strong> ${esc(receipt.approvalStatus)} • <strong>Issue Date:</strong> ${esc(receipt.issueDateLabel)}</div>
          <div><strong>Approved By:</strong> ${esc(receipt.approvingAccountLabel)}</div>
          <div style="font-family:monospace;font-size:0.76rem;word-break:break-all;"><strong>SHA-256:</strong> ${esc(receipt.sha256Hash || "N/A")}</div>
        </div>
      ` : ""}
    `;
  } catch (err) {
    resultEl.innerHTML = `<span style="color:var(--danger);">Lookup failed: ${esc(err.message)}</span>`;
  }
}

document.getElementById("verifyForm")?.addEventListener("submit", (e) => {
  e.preventDefault();
  runLookup();
});

const urlCode = new URLSearchParams(window.location.search).get("code");
if (urlCode && codeEl) {
  codeEl.value = urlCode;
  runLookup();
}
