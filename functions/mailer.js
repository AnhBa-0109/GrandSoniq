let nodemailer = null;
try {
  nodemailer = require("nodemailer");
} catch (_) {
  nodemailer = null;
}

function getMailerMode() {
  if (process.env.RESEND_API_KEY) return "resend";
  if (nodemailer && process.env.SMTP_HOST && process.env.SMTP_USER && process.env.SMTP_PASS) {
    return "smtp";
  }
  return "disabled";
}

async function sendTransactionalEmail({ to, template, category = "account" }) {
  const recipient = String(to ?? "").trim();
  if (!recipient || !recipient.includes("@")) {
    return { sent: false, reason: "invalid_recipient" };
  }
  if (!template || !template.subject || !template.html) {
    return { sent: false, reason: "invalid_template" };
  }

  const mode = getMailerMode();
  const fromAddress = process.env.MAIL_FROM || "GrandSoniq <no-reply@grandsoniq.web.app>";

  try {
    if (mode === "resend") {
      const res = await fetch("https://api.resend.com/emails", {
        method: "POST",
        headers: {
          Authorization: `Bearer ${process.env.RESEND_API_KEY}`,
          "Content-Type": "application/json"
        },
        body: JSON.stringify({
          from: fromAddress,
          to: [recipient],
          subject: template.subject,
          html: template.html,
          text: template.text || ""
        })
      });
      if (!res.ok) {
        console.warn(`[mailer] Resend trả về trạng thái ${res.status} (${category})`);
        return { sent: false, reason: `http_${res.status}` };
      }
      return { sent: true, provider: "resend" };
    }

    if (mode === "smtp") {
      const transporter = nodemailer.createTransport({
        host: process.env.SMTP_HOST,
        port: Number(process.env.SMTP_PORT || 587),
        secure: String(process.env.SMTP_SECURE || "").toLowerCase() === "true",
        auth: {
          user: process.env.SMTP_USER,
          pass: process.env.SMTP_PASS
        }
      });
      await transporter.sendMail({
        from: fromAddress,
        to: recipient,
        subject: template.subject,
        text: template.text || "",
        html: template.html
      });
      return { sent: true, provider: "smtp" };
    }

    console.info(`[mailer] Bỏ qua gửi email (${category}) vì chưa cấu hình RESEND_API_KEY hoặc SMTP.`);
    return { sent: false, reason: "unconfigured" };
  } catch (err) {
    console.warn(`[mailer] Lỗi gửi email (${category}):`, err?.message || "unknown");
    return { sent: false, reason: "send_failed" };
  }
}

module.exports = {
  sendTransactionalEmail
};
