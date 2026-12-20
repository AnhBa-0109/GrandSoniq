const BRAND_BG = "#111514";
const BRAND_PANEL = "#1B211E";
const BRAND_ELEVATED = "#232A26";
const BRAND_ACCENT = "#DFFF73";
const BRAND_TEXT = "#F4F5F1";
const BRAND_MUTED = "#B8BFB8";
const BRAND_BORDER = "#2A322E";
const DEFAULT_APP_URL = "https://grandsoniq.web.app";

function escapeHtml(value) {
  return String(value ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

function safeHref(url) {
  const raw = String(url ?? "").trim();
  if (/^https:\/\//i.test(raw)) return escapeHtml(raw);
  return DEFAULT_APP_URL;
}

function renderEmailShell({
  preheader,
  badgeLabel,
  heading,
  greetingName,
  bodyParagraphs,
  highlightBoxHtml = "",
  ctaLabel = "",
  ctaUrl = "",
  footnote = ""
}) {
  const safeName = escapeHtml((greetingName || "bạn").trim() || "bạn");
  const safePreheader = escapeHtml(preheader);
  const safeBadge = escapeHtml(badgeLabel);
  const safeHeading = escapeHtml(heading);

  const paragraphsHtml = bodyParagraphs
    .filter(Boolean)
    .map(
      (line) =>
        `<p style="margin:0 0 14px 0;font-family:Arial,'Helvetica Neue',Helvetica,sans-serif;font-size:15px;line-height:24px;color:${BRAND_TEXT};">${escapeHtml(line)}</p>`
    )
    .join("");

  const ctaHtml = ctaLabel
    ? `
      <table role="presentation" cellpadding="0" cellspacing="0" border="0" style="margin:22px 0 18px 0;">
        <tr>
          <td align="center" bgcolor="${BRAND_ACCENT}" style="border-radius:999px;">
            <a href="${safeHref(ctaUrl)}" target="_blank" style="display:inline-block;padding:13px 28px;font-family:Arial,'Helvetica Neue',Helvetica,sans-serif;font-size:14px;font-weight:bold;color:#111514;text-decoration:none;border-radius:999px;">
              ${escapeHtml(ctaLabel)}
            </a>
          </td>
        </tr>
      </table>`
    : "";

  const footnoteHtml = footnote
    ? `<p style="margin:14px 0 0 0;font-family:Arial,'Helvetica Neue',Helvetica,sans-serif;font-size:13px;line-height:20px;color:${BRAND_MUTED};">${escapeHtml(footnote)}</p>`
    : "";

  return `<!DOCTYPE html>
<html lang="vi">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>${safeHeading}</title>
</head>
<body style="margin:0;padding:0;background-color:${BRAND_BG};font-family:Arial,'Helvetica Neue',Helvetica,sans-serif;">
  <div style="display:none;max-height:0;overflow:hidden;opacity:0;color:transparent;">${safePreheader}</div>
  <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0" bgcolor="${BRAND_BG}">
    <tr>
      <td align="center" style="padding:28px 14px;">
        <!--[if mso]>
        <table role="presentation" width="600" cellpadding="0" cellspacing="0" border="0"><tr><td>
        <![endif]-->
        <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0" style="max-width:600px;background-color:${BRAND_PANEL};border:1px solid ${BRAND_BORDER};border-radius:16px;">
          <tr>
            <td style="padding:24px 28px 18px 28px;border-bottom:1px solid ${BRAND_BORDER};">
              <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0">
                <tr>
                  <td align="left" style="vertical-align:middle;">
                    <table role="presentation" cellpadding="0" cellspacing="0" border="0">
                      <tr>
                        <td bgcolor="${BRAND_ACCENT}" style="width:32px;height:32px;border-radius:8px;text-align:center;vertical-align:middle;font-family:Arial,sans-serif;font-size:17px;font-weight:bold;color:#111514;">G</td>
                        <td style="padding-left:10px;font-family:Arial,sans-serif;font-size:20px;font-weight:bold;color:${BRAND_TEXT};letter-spacing:-0.2px;">GrandSoniq</td>
                      </tr>
                    </table>
                  </td>
                  <td align="right" style="vertical-align:middle;">
                    <span style="display:inline-block;padding:5px 11px;border-radius:999px;background-color:${BRAND_ELEVATED};border:1px solid ${BRAND_BORDER};font-family:Arial,sans-serif;font-size:11px;font-weight:bold;color:${BRAND_ACCENT};">${safeBadge}</span>
                  </td>
                </tr>
              </table>
            </td>
          </tr>
          <tr>
            <td style="padding:28px 28px 24px 28px;">
              <h1 style="margin:0 0 16px 0;font-family:Arial,'Helvetica Neue',Helvetica,sans-serif;font-size:22px;line-height:30px;font-weight:bold;color:${BRAND_TEXT};">${safeHeading}</h1>
              <p style="margin:0 0 14px 0;font-family:Arial,'Helvetica Neue',Helvetica,sans-serif;font-size:15px;line-height:24px;color:${BRAND_TEXT};">Xin chào ${safeName},</p>
              ${paragraphsHtml}
              ${highlightBoxHtml}
              ${ctaHtml}
              ${footnoteHtml}
            </td>
          </tr>
          <tr>
            <td style="padding:18px 28px 24px 28px;border-top:1px solid ${BRAND_BORDER};background-color:${BRAND_BG};border-bottom-left-radius:16px;border-bottom-right-radius:16px;">
              <p style="margin:0 0 6px 0;font-family:Arial,'Helvetica Neue',Helvetica,sans-serif;font-size:12px;line-height:18px;color:${BRAND_MUTED};">
                Email này được gửi tự động từ hệ thống GrandSoniq. Vui lòng không chia sẻ mã xác thực hoặc liên kết bảo mật cho người khác.
              </p>
              <p style="margin:0;font-family:Arial,'Helvetica Neue',Helvetica,sans-serif;font-size:12px;line-height:18px;color:${BRAND_MUTED};">
                Bạn có thể điều chỉnh tùy chọn nhận thông báo trong mục <strong style="color:${BRAND_TEXT};">Cài đặt &gt; Thông báo</strong> trên ứng dụng GrandSoniq.
              </p>
            </td>
          </tr>
        </table>
        <!--[if mso]>
        </td></tr></table>
        <![endif]-->
      </td>
    </tr>
  </table>
</body>
</html>`;
}

function buildVerificationEmail({ displayName = "bạn", code = "", expiresMinutes = 10 }) {
  const safeCode = escapeHtml(code);
  const mins = Number(expiresMinutes) > 0 ? Number(expiresMinutes) : 10;
  const codeBox = safeCode
    ? `<table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0" style="margin:18px 0;">
         <tr>
           <td align="center" bgcolor="${BRAND_ELEVATED}" style="padding:18px;border-radius:12px;border:1px solid ${BRAND_BORDER};">
             <span style="font-family:'Courier New',Courier,monospace;font-size:30px;font-weight:bold;letter-spacing:6px;color:${BRAND_ACCENT};">${safeCode}</span>
           </td>
         </tr>
       </table>`
    : "";

  return {
    subject: "Mã xác thực tài khoản GrandSoniq",
    text: `Xin chào ${displayName}, mã xác thực GrandSoniq của bạn là ${code}. Mã có hiệu lực trong ${mins} phút.`,
    html: renderEmailShell({
      preheader: `Mã xác thực GrandSoniq của bạn có hiệu lực trong ${mins} phút.`,
      badgeLabel: "Xác thực email",
      heading: "Xác thực địa chỉ email của bạn",
      greetingName: displayName,
      bodyParagraphs: [
        "Vui lòng nhập mã xác thực bên dưới vào ứng dụng GrandSoniq để hoàn tất bước kiểm tra bảo mật tài khoản."
      ],
      highlightBoxHtml: codeBox,
      footnote: `Mã có hiệu lực trong ${mins} phút. Nếu bạn không thực hiện yêu cầu này, hãy bỏ qua email.`
    })
  };
}

function buildWelcomeEmail({ displayName = "bạn", appUrl = DEFAULT_APP_URL }) {
  return {
    subject: "Chào mừng bạn đến với GrandSoniq",
    text: `Xin chào ${displayName}, cảm ơn bạn đã tham gia GrandSoniq. Mở ứng dụng để khám phá hàng ngàn bài hát và playlist cá nhân hóa.`,
    html: renderEmailShell({
      preheader: "Tài khoản GrandSoniq của bạn đã sẵn sàng.",
      badgeLabel: "Chào mừng",
      heading: "Chào mừng đến với GrandSoniq",
      greetingName: displayName,
      bodyParagraphs: [
        "Tài khoản của bạn đã được kích hoạt thành công. Giờ đây bạn có thể nghe nhạc chất lượng cao, tạo playlist cộng tác và theo dõi những nghệ sĩ yêu thích.",
        "Hãy mở ứng dụng để bắt đầu khám phá bảng xếp hạng và gợi ý dành riêng cho bạn."
      ],
      ctaLabel: "Khám phá GrandSoniq",
      ctaUrl: appUrl
    })
  };
}

function buildPasswordResetEmail({ displayName = "bạn", resetUrl = DEFAULT_APP_URL, expiresMinutes = 30 }) {
  const mins = Number(expiresMinutes) > 0 ? Number(expiresMinutes) : 30;
  return {
    subject: "Đặt lại mật khẩu tài khoản GrandSoniq",
    text: `Xin chào ${displayName}, nhấn vào liên kết sau để đặt lại mật khẩu GrandSoniq (hết hạn sau ${mins} phút): ${resetUrl}`,
    html: renderEmailShell({
      preheader: "Yêu cầu đặt lại mật khẩu tài khoản GrandSoniq.",
      badgeLabel: "Bảo mật",
      heading: "Đặt lại mật khẩu của bạn",
      greetingName: displayName,
      bodyParagraphs: [
        "Chúng tôi nhận được yêu cầu đặt lại mật khẩu cho tài khoản GrandSoniq liên kết với địa chỉ email này.",
        "Nhấn nút bên dưới để tạo mật khẩu mới. Liên kết chỉ sử dụng một lần."
      ],
      ctaLabel: "Đặt lại mật khẩu",
      ctaUrl: resetUrl,
      footnote: `Liên kết sẽ hết hạn sau ${mins} phút. Nếu bạn không gửi yêu cầu này, tài khoản vẫn an toàn và bạn có thể bỏ qua email.`
    })
  };
}

function buildSecurityAlertEmail({
  displayName = "bạn",
  eventTitle = "Cập nhật bảo mật tài khoản",
  eventDetail = "Trạng thái hoặc quyền truy cập tài khoản GrandSoniq của bạn vừa được cập nhật.",
  securityUrl = DEFAULT_APP_URL
}) {
  const detailBox = `<table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0" style="margin:16px 0;">
    <tr>
      <td bgcolor="${BRAND_ELEVATED}" style="padding:14px 16px;border-radius:12px;border-left:4px solid ${BRAND_ACCENT};">
        <p style="margin:0;font-family:Arial,sans-serif;font-size:14px;line-height:22px;color:${BRAND_TEXT};">${escapeHtml(eventDetail)}</p>
      </td>
    </tr>
  </table>`;

  return {
    subject: `[GrandSoniq] ${eventTitle}`,
    text: `Xin chào ${displayName}, ${eventTitle}: ${eventDetail}`,
    html: renderEmailShell({
      preheader: eventTitle,
      badgeLabel: "Cảnh báo bảo mật",
      heading: eventTitle,
      greetingName: displayName,
      bodyParagraphs: [
        "Đây là thông báo bảo mật quan trọng liên quan đến tài khoản GrandSoniq của bạn:"
      ],
      highlightBoxHtml: detailBox,
      ctaLabel: "Kiểm tra tài khoản",
      ctaUrl: securityUrl,
      footnote: "Nếu bạn không thực hiện hoặc không nhận ra thay đổi này, vui lòng đổi mật khẩu ngay và liên hệ bộ phận hỗ trợ."
    })
  };
}

function buildPremiumEmail({
  displayName = "bạn",
  planLabel = "Gói tháng",
  statusTitle = "GrandSoniq Premium đã được kích hoạt",
  statusDetail = "Bạn đã mở khóa quyền lợi nghe nhạc Lossless, tải nhạc offline và không giới hạn AI Playlist.",
  validUntilText = "",
  manageUrl = DEFAULT_APP_URL
}) {
  const summaryRows = [
    `<tr><td style="padding:6px 0;font-size:13px;color:${BRAND_MUTED};">Gói dịch vụ</td><td align="right" style="padding:6px 0;font-size:13px;font-weight:bold;color:${BRAND_TEXT};">${escapeHtml(planLabel)}</td></tr>`,
    validUntilText
      ? `<tr><td style="padding:6px 0;font-size:13px;color:${BRAND_MUTED};">Hiệu lực đến</td><td align="right" style="padding:6px 0;font-size:13px;font-weight:bold;color:${BRAND_ACCENT};">${escapeHtml(validUntilText)}</td></tr>`
      : ""
  ].join("");

  const summaryBox = `<table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0" style="margin:16px 0;">
    <tr>
      <td bgcolor="${BRAND_ELEVATED}" style="padding:14px 16px;border-radius:12px;border:1px solid ${BRAND_BORDER};">
        <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0">${summaryRows}</table>
      </td>
    </tr>
  </table>`;

  return {
    subject: `[GrandSoniq] ${statusTitle}`,
    text: `Xin chào ${displayName}, ${statusTitle} (${planLabel}). ${statusDetail}${validUntilText ? ` Hiệu lực đến: ${validUntilText}.` : ""}`,
    html: renderEmailShell({
      preheader: statusTitle,
      badgeLabel: "GrandSoniq Premium",
      heading: statusTitle,
      greetingName: displayName,
      bodyParagraphs: [statusDetail],
      highlightBoxHtml: summaryBox,
      ctaLabel: "Mở GrandSoniq",
      ctaUrl: manageUrl
    })
  };
}

function buildModerationDecisionEmail({
  displayName = "bạn",
  itemType = "song",
  itemTitle = "",
  publisherName = "",
  decision = "rejected",
  reason = "",
  manageUrl = DEFAULT_APP_URL
}) {
  const isRemoved = decision === "removed";
  const typeLabel = itemType === "album"
    ? "Album"
    : (itemType === "playlist" ? "Playlist" : (itemType === "comment" ? "Bình luận" : "Bài hát"));
  const cleanTitle = String(itemTitle || "").trim() || typeLabel;
  const cleanReason = String(reason || "").trim() || "Chưa đạt chuẩn phát hành của GrandSoniq.";
  const badgeLabel = isRemoved ? "Gỡ vi phạm" : "Kiểm duyệt nội dung";
  const heading = isRemoved
    ? `${typeLabel} "${cleanTitle}" đã bị gỡ khỏi hệ thống`
    : `${typeLabel} "${cleanTitle}" chưa được phê duyệt`;
  const statusText = isRemoved ? "Đã gỡ vi phạm" : "Từ chối duyệt";
  const alertColor = "#FF6B6B";

  const rows = [
    `<tr><td style="padding:5px 0;font-size:13px;color:${BRAND_MUTED};">Nội dung</td><td align="right" style="padding:5px 0;font-size:13px;font-weight:bold;color:${BRAND_TEXT};">${escapeHtml(typeLabel)}: ${escapeHtml(cleanTitle)}</td></tr>`,
    publisherName
      ? `<tr><td style="padding:5px 0;font-size:13px;color:${BRAND_MUTED};">Đơn vị phát hành</td><td align="right" style="padding:5px 0;font-size:13px;font-weight:bold;color:${BRAND_TEXT};">${escapeHtml(publisherName)}</td></tr>`
      : "",
    `<tr><td style="padding:5px 0;font-size:13px;color:${BRAND_MUTED};">Trạng thái</td><td align="right" style="padding:5px 0;font-size:13px;font-weight:bold;color:${alertColor};">${statusText}</td></tr>`
  ].join("");

  const highlightBoxHtml = `
    <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0" style="margin:16px 0;">
      <tr>
        <td bgcolor="${BRAND_ELEVATED}" style="padding:14px 16px;border-radius:12px;border:1px solid ${BRAND_BORDER};border-left:4px solid ${alertColor};">
          <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0" style="margin-bottom:10px;">${rows}</table>
          <p style="margin:0 0 4px 0;font-family:Arial,sans-serif;font-size:12px;font-weight:bold;color:${BRAND_MUTED};">Lý do kiểm duyệt</p>
          <p style="margin:0;font-family:Arial,sans-serif;font-size:14px;line-height:22px;color:${BRAND_TEXT};">${escapeHtml(cleanReason)}</p>
        </td>
      </tr>
    </table>`;

  return {
    subject: `[GrandSoniq] ${heading}`,
    text: `Xin chào ${displayName}, ${heading}.${publisherName ? ` Đơn vị phát hành: ${publisherName}.` : ""} Lý do: ${cleanReason}`,
    html: renderEmailShell({
      preheader: `${heading} — Lý do: ${cleanReason}`,
      badgeLabel,
      heading,
      greetingName: displayName,
      bodyParagraphs: [
        isRemoved
          ? `Đội ngũ kiểm duyệt GrandSoniq vừa gỡ nội dung "${cleanTitle}" khỏi hệ thống do vi phạm chính sách phát hành.`
          : `Đội ngũ kiểm duyệt GrandSoniq rất tiếc chưa thể phê duyệt nội dung "${cleanTitle}" ở thời điểm hiện tại.`,
        "Vui lòng xem lý do chi tiết bên dưới để chỉnh sửa lại nội dung hoặc thông tin phát hành trước khi gửi duyệt lại."
      ],
      highlightBoxHtml,
      ctaLabel: "Mở GrandSoniq",
      ctaUrl: manageUrl,
      footnote: "Nếu cần hỗ trợ thêm về bản quyền hoặc tiêu chuẩn phát hành, vui lòng liên hệ qua mục Hỗ trợ trong ứng dụng."
    })
  };
}

module.exports = {
  buildVerificationEmail,
  buildWelcomeEmail,
  buildPasswordResetEmail,
  buildSecurityAlertEmail,
  buildPremiumEmail,
  buildModerationDecisionEmail
};
