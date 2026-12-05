const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type, Authorization"
};

const json = (data, status = 200) => new Response(JSON.stringify(data), {
  status,
  headers: { ...cors, "Content-Type": "application/json; charset=utf-8", "Cache-Control": "no-store" }
});

const SYSTEM = "Kamu adalah asisten pendamping permainan Gaple double-six berbahasa Indonesia. Jawab singkat, jelas, dan ramah. Gunakan hanya data papan, kartu tangan, dan giliran yang diberikan. Jangan mengarang kartu lawan atau menjamin kemenangan. Berikan saran langkah beserta alasan singkat. Jika data kurang, jelaskan keterbatasannya.";

function validTiles(list) {
  return Array.isArray(list) ? list
    .filter(t => Array.isArray(t) && t.length >= 2 &&
      Number.isInteger(+t[0]) && Number.isInteger(+t[1]) &&
      +t[0] >= 0 && +t[0] <= 6 && +t[1] >= 0 && +t[1] <= 6)
    .map(t => [+t[0], +t[1]]) : [];
}

function parseJsonContent(content) {
  const text = Array.isArray(content) ? content.map(x => x.text || "").join("\n") : String(content || "");
  const clean = text.replace(/```(?:json)?/gi, "").replace(/```/g, "").trim();
  const start = clean.indexOf("{"), end = clean.lastIndexOf("}");
  if (start < 0 || end < start) throw new Error("AI tidak mengembalikan data yang bisa dibaca.");
  return JSON.parse(clean.slice(start, end + 1));
}

async function callAI(env, messages, options = {}) {
  const base = String(env.FREELLMAPI_BASE_URL || "").replace(/\/$/, "");
  const key = env.FREELLMAPI_API_KEY;
  if (!base || !key) throw new Error("Server AI belum dikonfigurasi. FREELLMAPI_BASE_URL dan FREELLMAPI_API_KEY perlu diisi pada Cloudflare Worker Settings > Variables.");
  const response = await fetch(base + "/v1/chat/completions", {
    method: "POST",
    headers: { "Authorization": "Bearer " + key, "Content-Type": "application/json" },
    body: JSON.stringify({
      model: "auto",
      temperature: options.temperature ?? 0.2,
      max_tokens: options.max_tokens ?? 700,
      messages
    })
  });
  const raw = await response.text();
  if (!response.ok) throw new Error("Layanan AI membalas HTTP " + response.status + ": " + raw.slice(0, 300));
  const data = JSON.parse(raw);
  const content = data.choices?.[0]?.message?.content;
  if (!content) throw new Error("Layanan AI tidak memberikan jawaban.");
  return content;
}

async function analyze(request, env, mode) {
  const body = await request.json();
  const image = body.image;
  if (typeof image !== "string" || !/^data:image\/(jpeg|jpg|png|webp);base64,[A-Za-z0-9+/=]+$/.test(image)) {
    return json({ error: "Format gambar tidak valid." }, 400);
  }
  if (image.length > 12 * 1024 * 1024) return json({ error: "Gambar terlalu besar (maksimum 9 MB)." }, 413);
  const prompt = mode === "screen"
    ? "Kamu adalah pembaca papan permainan domino gaple double-six. Analisis tangkapan layar permainan. Baca HANYA kartu domino yang jelas berada di RANTAI PAPAN permainan (kartu yang sudah dimainkan), jangan baca kartu tangan pemain, skor, angka UI, ikon, avatar, tombol, atau teks. Urutkan kartu papan dari ujung kiri ke kanan sesuai rantai yang terlihat. Setiap kartu adalah [titik sisi kiri, titik sisi kanan], angka 0 sampai 6. Jangan menebak kartu buram/tertutup. Jika tidak yakin, abaikan. Balas JSON saja: {\"tiles\":[[a,b],[c,d]],\"uncertain\":0,\"note\":\"keterangan singkat\"}. Jika papan tidak terlihat, tiles harus []."
    : "Kamu adalah pembaca kartu domino gaple double-six. Identifikasi kartu fisik yang ada di tangan pemain dan terlihat jelas. Hitung titik pada kedua belah kartu. Abaikan kartu papan, skor, ikon, angka UI, dan objek yang bukan kartu. Jangan menebak; kartu tidak jelas masukkan ke ragu. Balas JSON saja: {\"tiles\":[[a,b]],\"ragu\":[[c,d]]}. Semua angka 0 sampai 6.";
  const content = await callAI(env, [{
    role: "user",
    content: [
      { type: "text", text: prompt },
      { type: "image_url", image_url: { url: image, detail: "high" } }
    ]
  }]);
  const parsed = parseJsonContent(content);
  return json({
    tiles: validTiles(parsed.tiles),
    ragu: validTiles(parsed.ragu),
    note: String(parsed.note || "").slice(0, 240),
    uncertain: Number(parsed.uncertain) || 0
  });
}

async function assistant(request, env) {
  const body = await request.json();
  const message = String(body.message || "").slice(0, 1200);
  if (!message.trim()) return json({ error: "Pesan kosong." }, 400);
  const context = JSON.stringify(body.context || {}).slice(0, 7000);
  const history = Array.isArray(body.history) ? body.history.slice(-8).map(item => ({
    role: item.role === "assistant" ? "assistant" : "user",
    content: String(item.content || "").slice(0, 1000)
  })) : [];
  const answer = await callAI(env, [
    { role: "system", content: SYSTEM },
    { role: "system", content: "KONTEKS PERMAINAN SAAT INI: " + context },
    ...history,
    { role: "user", content: message }
  ], { temperature: 0.35, max_tokens: 450 });
  return json({ answer: String(answer).slice(0, 2200) });
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (request.method === "OPTIONS") return new Response(null, { status: 204, headers: cors });
    if (request.method === "GET" && url.pathname === "/health") {
      return json({
        ok: true,
        service: "penganalisis-gaple-ai",
        aiConfigured: Boolean(env.FREELLMAPI_BASE_URL && env.FREELLMAPI_API_KEY)
      });
    }
    try {
      if (request.method === "POST" && url.pathname === "/api/public/screen") return await analyze(request, env, "screen");
      if (request.method === "POST" && url.pathname === "/api/public/scan") return await analyze(request, env, "hand");
      if (request.method === "POST" && url.pathname === "/api/public/assistant") return await assistant(request, env);
      if (request.method === "POST" && url.pathname === "/api/public/voice") return json({ error: "Input suara belum didukung oleh backend ini. Gunakan input suara bawaan Android/keyboard untuk sementara." }, 501);
    } catch (error) {
      return json({ error: error?.message || "Permintaan gagal diproses." }, 502);
    }
    if (env.ASSETS) return env.ASSETS.fetch(request);
    return json({ error: "Endpoint tidak ditemukan." }, 404);
  }
};
