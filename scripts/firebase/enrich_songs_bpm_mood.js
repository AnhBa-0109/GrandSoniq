const dotenv = require("dotenv");
const fs = require("fs");
const path = require("path");
const { initFirestore } = require("./lib/helpers");

const BASE_DIR = __dirname;
dotenv.config({ path: path.join(BASE_DIR, ".env") });

/**
 * Bảng gán chuẩn hóa bpm, mood và vibe_tags cho các bài hát hiện có trong kho GrandSoniq.
 * Mục tiêu: giúp AI Playlist lọc theo nhịp độ (BPM), tâm trạng (Mood) và điều kiện loại trừ (-rap, -remix...) chính xác.
 */
const CURATED_SONG_METADATA = {
  song_all_i_want_for_christmas_is_you_mariah_carey: { bpm: 150, mood: "Happy", vibe_tags: ["christmas", "holiday", "upbeat", "pop"] },
  song_oh_santa_mariah_carey_ariana_grande_jennifer_hudson: { bpm: 160, mood: "Energetic", vibe_tags: ["christmas", "holiday", "upbeat", "party"] },
  song_anh_sai_duong_em_nham_huong_the_masked_singer_lion_vui_tuoi: { bpm: 76, mood: "Sad", vibe_tags: ["ballad_sad", "late_night", "rainy_night", "heartbreak"] },
  song_bo_vai_cua_me_the_masked_singer_lion_vui_tuoi_xuan_dinh_k_y: { bpm: 68, mood: "Sad", vibe_tags: ["family", "emotional", "acoustic", "late_night"] },
  song_bong_phu_hoa_phuong_my_chi_dtap: { bpm: 78, mood: "Sad", vibe_tags: ["dramatic", "dark", "late_night", "folklore"] },
  song_bua_yeu_bich_phuong: { bpm: 108, mood: "Romantic", vibe_tags: ["chill", "groove", "night_drive", "vpop"] },
  song_buong_lop_mat_na_the_masked_singer_khi_xu_mi: { bpm: 76, mood: "Sad", vibe_tags: ["ballad_sad", "late_night", "rainy_night", "focus"] },
  song_chi_em_biet_em_dau_the_masked_singer_bao_berry: { bpm: 70, mood: "Sad", vibe_tags: ["ballad_sad", "heartbreak", "rainy_night", "late_night"] },
  song_chiec_luoc_nga_feat_kim_tu_long_phuong_my_chi_dtap: { bpm: 72, mood: "Sad", vibe_tags: ["emotional", "folklore", "late_night", "slow"] },
  song_chiec_thuyen_ngoai_sa_feat_trung_quan_phuong_my_chi_dtap: { bpm: 78, mood: "Sad", vibe_tags: ["dramatic", "rainy_night", "late_night", "emotional"] },
  song_chung_ta_khong_thuoc_ve_nhau_son_tung_m_tp: { bpm: 105, mood: "Sad", vibe_tags: ["vpop", "breakup", "dance_sad"] },
  song_co_ai_thuong_em_nhu_anh_feat_touliver_toc_tien_touliver: { bpm: 82, mood: "Sad", vibe_tags: ["ballad_sad", "rainy_night", "late_night", "coding"] },
  song_da_doan_the_masked_singer_mad_long: { bpm: 74, mood: "Sad", vibe_tags: ["ballad_sad", "late_night", "emotional"] },
  song_dau_co_loi_lam_the_masked_singer_koalaoke_buitruonglinh: { bpm: 72, mood: "Sad", vibe_tags: ["ballad_sad", "rainy_night", "late_night", "coding"] },
  song_day_dai_duong_the_masked_singer_cau_tu_lanh: { bpm: 72, mood: "Dark", vibe_tags: ["sad", "deep", "late_night", "rainy_night"] },
  song_de_mi_noi_cho_ma_nghe_hoang_thuy_linh: { bpm: 118, mood: "Energetic", vibe_tags: ["upbeat", "folklore", "party", "happy"] },
  song_doi_mat_mua_thu_the_masked_singer_lion_vui_tuoi: { bpm: 75, mood: "Sad", vibe_tags: ["autumn", "chill", "rainy_night", "late_night", "coding"] },
  song_e_la_khong_the_the_masked_singer_rabibuum: { bpm: 72, mood: "Sad", vibe_tags: ["ballad_sad", "rainy_night", "late_night", "heartbreak"] },
  song_em_cua_ngay_hom_qua_son_tung_m_tp: { bpm: 124, mood: "Energetic", vibe_tags: ["dance", "upbeat", "workout", "vpop"] },
  song_gio_thi_buitruonglinh: { bpm: 74, mood: "Sad", vibe_tags: ["chill", "rainy_night", "late_night", "coding", "acoustic"] },
  song_goi_gam_phuong_my_chi_dtap: { bpm: 116, mood: "Energetic", vibe_tags: ["upbeat", "folklore", "vpop"] },
  song_hai_dua_tre_feat_suboi_phuong_my_chi_dtap: { bpm: 96, mood: "Dark", vibe_tags: ["rap", "feat_rap", "hip-hop", "storytelling"] },
  song_kho_bau_s_trong_rhymastic: { bpm: 94, mood: "Romantic", vibe_tags: ["chill", "vpop", "late_night", "feat_rap"] },
  song_la_lung_vu: { bpm: 76, mood: "Sad", vibe_tags: ["indie", "chill", "rainy_night", "late_night", "coding", "focus"] },
  song_loi_noi_doi_cua_cha_the_masked_singer_co_sao: { bpm: 68, mood: "Sad", vibe_tags: ["family", "emotional", "slow", "late_night"] },
  song_luu_nien_jack_j97: { bpm: 92, mood: "Chill", vibe_tags: ["nostalgic", "late_night", "coding", "vpop"] },
  song_mashup_cat_doi_noi_sau_co_don_tren_sofa_the_masked_singer_mimibu_rabibuum_mad_long_khi_xu_mi: { bpm: 124, mood: "Energetic", vibe_tags: ["mashup", "remix", "dance", "night_drive"] },
  song_mashup_khong_dau_nua_roi_mrt_the_masked_singer_co_sao_heo_ma_hong_lion_vui_tuoi_de_du_ky: { bpm: 126, mood: "Energetic", vibe_tags: ["mashup", "remix", "workout", "party"] },
  song_mat_ket_noi_duong_domic: { bpm: 84, mood: "Sad", vibe_tags: ["ballad_sad", "rainy_night", "late_night", "coding"] },
  song_minh_yeu_nhau_di_bich_phuong: { bpm: 108, mood: "Happy", vibe_tags: ["romantic", "sweet", "cafe", "vpop"] },
  song_mot_nam_moi_binh_an_son_tung_m_tp: { bpm: 112, mood: "Happy", vibe_tags: ["tet", "holiday", "upbeat", "family"] },
  song_nam_qua_da_lam_gi_bui_cong_nam: { bpm: 98, mood: "Happy", vibe_tags: ["tet", "family", "acoustic", "warm"] },
  song_nang_tho_hoang_dung: { bpm: 72, mood: "Sad", vibe_tags: ["romantic", "chill", "rainy_night", "late_night", "coding", "acoustic"] },
  song_net_duyen_viet_nam_the_masked_singer_heo_ma_hong_nguyen_thu_hang: { bpm: 90, mood: "Chill", vibe_tags: ["folklore", "calm", "soft"] },
  song_nguoi_con_gai_nam_nghe_bien_hat_phuong_my_chi_dtap: { bpm: 75, mood: "Sad", vibe_tags: ["chill", "rainy_night", "late_night", "coding"] },
  song_nhung_ngay_troi_bao_la_jun_pham_bui_cong_nam_rhymastic_duy_khanh_ngoc_thanh_tam: { bpm: 86, mood: "Chill", vibe_tags: ["healing", "acoustic", "focus", "cafe"] },
  song_nhung_ngoi_sao_xa_xoi_phuong_my_chi_dtap: { bpm: 114, mood: "Energetic", vibe_tags: ["upbeat", "inspiring", "vpop"] },
  song_noi_nay_co_anh_son_tung_m_tp: { bpm: 106, mood: "Romantic", vibe_tags: ["happy", "sweet", "cafe", "chill"] },
  song_roi_nang_cai_ly_remix_ducati_remix_nal: { bpm: 132, mood: "Energetic", vibe_tags: ["remix", "vinahouse", "edm", "party", "workout"] },
  song_tai_but_anh_yeu_em_the_masked_singer_de_du_ky: { bpm: 72, mood: "Sad", vibe_tags: ["romantic", "ballad_sad", "rainy_night", "late_night"] },
  song_tet_binh_an_remix_hana_cam_tien_9c_media: { bpm: 128, mood: "Energetic", vibe_tags: ["remix", "edm", "tet", "party", "workout"] },
  song_tet_da_ve_day_remix_hana_cam_tien: { bpm: 128, mood: "Energetic", vibe_tags: ["remix", "edm", "tet", "party", "workout"] },
  song_tet_dong_day_khoa_nguyen_khoa: { bpm: 118, mood: "Happy", vibe_tags: ["tet", "holiday", "upbeat", "party"] },
  song_tet_nay_con_se_ve_bui_cong_nam: { bpm: 88, mood: "Happy", vibe_tags: ["tet", "family", "warm", "acoustic"] },
  song_tet_ta_ve_dong_nhi_jun_pham_bui_cong_nam_khoai_lang_thang: { bpm: 116, mood: "Happy", vibe_tags: ["tet", "holiday", "upbeat"] },
  song_tet_vo_ve_dong_nhi_bui_cong_nam_jun_pham: { bpm: 104, mood: "Happy", vibe_tags: ["tet", "healing", "warm"] },
  song_thang_tu_la_loi_noi_doi_cua_em_ha_anh_tuan: { bpm: 74, mood: "Sad", vibe_tags: ["romantic", "chill", "rainy_night", "late_night", "coding"] },
  song_thanh_do_gurbane: { bpm: 96, mood: "Dark", vibe_tags: ["rap", "hip-hop", "urban", "night_drive"] },
  song_trang_non_the_masked_singer_co_sao: { bpm: 84, mood: "Chill", vibe_tags: ["romantic", "late_night", "focus", "calm"] },
  song_vi_nha_den: { bpm: 88, mood: "Chill", vibe_tags: ["rap", "hip-hop", "tet", "late_night", "healing"] },
  song_vu_tru_co_anh_phuong_my_chi_dtap_phao: { bpm: 122, mood: "Energetic", vibe_tags: ["rap", "feat_rap", "upbeat", "party", "workout"] },
  song_vu_tru_co_bay_phuong_my_chi_dtap: { bpm: 118, mood: "Energetic", vibe_tags: ["upbeat", "folklore", "inspiring"] },
  song_xin_cho_em_the_masked_singer_de_du_ky_lan_nha: { bpm: 74, mood: "Sad", vibe_tags: ["chill", "rainy_night", "late_night", "coding"] },
  song_xin_dung_lang_im_soobin: { bpm: 70, mood: "Sad", vibe_tags: ["ballad_sad", "rainy_night", "late_night", "coding"] },
  song_xuy_van_the_masked_singer_heo_ma_hong: { bpm: 92, mood: "Dark", vibe_tags: ["dramatic", "folklore", "experimental"] }
};

function inferFallbackMetadata(song) {
  const title = String(song.title || "").toLowerCase();
  const genreId = String(song.genre_id || song.genreId || "vpop").trim().toLowerCase();
  const vibeTags = [];

  if (title.includes("remix") || title.includes("mashup")) {
    vibeTags.push("remix", "party", "workout");
    return { bpm: 128, mood: "Energetic", vibe_tags: vibeTags };
  }
  if (genreId === "rap") {
    vibeTags.push("rap", "hip-hop");
    return { bpm: 95, mood: "Dark", vibe_tags: vibeTags };
  }
  if (genreId === "electronica") {
    vibeTags.push("edm", "workout", "party");
    return { bpm: 126, mood: "Energetic", vibe_tags: vibeTags };
  }
  if (genreId === "ballad") {
    vibeTags.push("ballad_sad", "late_night", "coding");
    return { bpm: 76, mood: "Sad", vibe_tags: vibeTags };
  }
  if (genreId === "chill" || genreId === "indie") {
    vibeTags.push("chill", "focus", "coding", "late_night");
    return { bpm: 84, mood: "Chill", vibe_tags: vibeTags };
  }
  if (title.includes("tết") || title.includes("christmas") || title.includes("santa")) {
    vibeTags.push("holiday", "upbeat");
    return { bpm: 115, mood: "Happy", vibe_tags: vibeTags };
  }
  return { bpm: 92, mood: "Chill", vibe_tags: ["vpop"] };
}

function buildUpdateForSong(songId, raw) {
  const preset = CURATED_SONG_METADATA[songId] || inferFallbackMetadata(raw);
  const existingBpm = typeof raw.bpm === "number" && raw.bpm >= 40 && raw.bpm <= 220 ? raw.bpm : null;
  const existingMood = typeof raw.mood === "string" ? raw.mood.trim() : "";
  const existingTags = Array.isArray(raw.vibe_tags) ? raw.vibe_tags.filter(Boolean) : [];

  const update = {};
  if (existingBpm === null || process.argv.includes("--force")) {
    update.bpm = preset.bpm;
  }
  if (!existingMood || existingMood.toLowerCase() === "chill" || process.argv.includes("--force")) {
    if (preset.mood && preset.mood !== existingMood) {
      update.mood = preset.mood;
    }
  }
  if (existingTags.length === 0 || process.argv.includes("--force")) {
    update.vibe_tags = preset.vibe_tags;
  }
  return update;
}

async function run() {
  const args = process.argv.slice(2);
  const confirm = args.includes("--confirm");
  const fromBackup = args.includes("--from-backup");

  if (fromBackup) {
    const backupFile = path.join(BASE_DIR, "backups", "cloud_snapshot_latest", "collections", "songs.json");
    const songs = JSON.parse(fs.readFileSync(backupFile, "utf8"));
    let count = 0;
    for (const s of songs) {
      const upd = buildUpdateForSong(s._id, s);
      if (Object.keys(upd).length > 0) {
        count += 1;
        console.log(`${s._id}: bpm=${upd.bpm ?? s.bpm}, mood=${upd.mood ?? s.mood}, tags=[${(upd.vibe_tags || []).join(", ")}]`);
      }
    }
    console.log(`\n[BACKUP DRY-RUN] Đã chuẩn hóa metadata cho ${count}/${songs.length} bài hát.`);
    return;
  }

  const db = initFirestore(BASE_DIR);
  const snap = await db.collection("songs").get();
  const pending = [];

  for (const doc of snap.docs) {
    const upd = buildUpdateForSong(doc.id, doc.data() || {});
    if (Object.keys(upd).length > 0) {
      pending.push({ ref: doc.ref, id: doc.id, title: doc.data()?.title || doc.id, upd });
    }
  }

  console.log(`Tổng bài trên Firestore: ${snap.size} | Cần cập nhật: ${pending.length}`);
  pending.slice(0, 15).forEach((item) => {
    console.log(` - ${item.id} (${item.title}): ${JSON.stringify(item.upd)}`);
  });
  if (pending.length > 15) {
    console.log(` ... và ${pending.length - 15} bài nữa.`);
  }

  if (!confirm) {
    console.log("\n[DRY-RUN] Chưa ghi lên Firestore. Chạy lại với cờ --confirm để áp dụng.");
    return;
  }

  for (let i = 0; i < pending.length; i += 400) {
    const batch = db.batch();
    for (const item of pending.slice(i, i + 400)) {
      batch.update(item.ref, item.upd);
    }
    await batch.commit();
  }
  console.log(`\n[SUCCESS] Đã cập nhật bpm, mood, vibe_tags cho ${pending.length} bài hát trên Firestore.`);
}

run().catch((err) => {
  console.error("Lỗi enrich_songs_bpm_mood:", err.message || err);
  process.exit(1);
});
