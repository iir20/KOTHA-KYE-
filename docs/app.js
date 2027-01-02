(function () {
  // 1. Honest video availability fallback (no fake slideshow!)
  const video = document.getElementById("brandVideo");
  const fallback = document.getElementById("videoFallback");
  if (video && fallback) {
    const showFallback = () => {
      fallback.hidden = false;
      video.controls = false;
    };
    const source = video.querySelector("source");
    if (source) {
      source.addEventListener("error", showFallback);
    }
    video.addEventListener("error", showFallback);
    // Probe whether docs/assets/kothakey-brand-video.mp4 actually exists
    fetch("assets/kothakey-brand-video.mp4", { method: "HEAD" })
      .then((res) => {
        if (!res.ok) showFallback();
      })
      .catch(showFallback);
  }

  // 2. Client-side Banglish -> Bangla live demo mirroring BanglishTransliterator.kt
  const lexicon = {
    ami: "আমি", amio: "আমিও", amra: "আমরা", amar: "আমার", amader: "আমাদের", amake: "আমাকে",
    tumi: "তুমি", tomar: "তোমার", tomake: "তোমাকে", apni: "আপনি", apnar: "আপনার",
    kemon: "কেমন", acho: "আছো", achho: "আছো", achen: "আছেন", achi: "আছি",
    valo: "ভালো", bhalo: "ভালো", falo: "ভালো", khub: "খুব", khoob: "খুব", onek: "অনেক",
    dhonnobad: "ধন্যবাদ", dhonyobad: "ধন্যবাদ", salam: "সালাম",
    jacchi: "যাচ্ছি", jachhi: "যাচ্ছি", zacchi: "যাচ্ছি", jabo: "যাবো", zabo: "যাবো",
    hocche: "হচ্ছে", hoche: "হচ্ছে", hoy: "হয়", hobe: "হবে",
    bujhlam: "বুঝলাম", bujlam: "বুঝলাম", bujhi: "বুঝি", bujhchi: "বুঝছি",
    parbo: "পারবো", parbona: "পারবো না", na: "না", ha: "হ্যাঁ",
    ekhon: "এখন", ekhoni: "এখনই", aj: "আজ", ajke: "আজকে", kal: "কাল", kalke: "কালকে",
    basha: "বাসা", basa: "বাসা", bashay: "বাসায়", basay: "বাসায়",
    ache: "আছে", achhe: "আছে", nei: "নেই", nai: "নাই",
    korchi: "করছি", korbo: "করবো", koro: "করো", pathabo: "পাঠাবো",
    bangla: "বাংলা", bangladesh: "বাংলাদেশ", dhaka: "ঢাকা", savar: "সাভার",
    ashulia: "আশুলিয়া", jamgora: "জামগড়া", ratul: "রাতুল",
    kotha: "কথা", kothay: "কোথায়", bhai: "ভাই", vai: "ভাই", bondhu: "বন্ধু",
    link: "link", whatsapp: "WhatsApp", facebook: "Facebook", messenger: "Messenger"
  };

  const keepEnglish = new Set([
    "office", "meeting", "class", "college", "school", "university", "exam", "note", "notes",
    "facebook", "whatsapp", "messenger", "youtube", "google", "chrome", "android", "phone",
    "mobile", "laptop", "internet", "wifi", "email", "message", "video", "audio", "call",
    "link", "app", "update", "download", "ok", "okay", "bye", "hi", "hello", "thanks", "sorry"
  ]);

  function shouldPreserveRaw(token) {
    const lower = token.toLowerCase();
    return (
      lower.startsWith("http://") ||
      lower.startsWith("https://") ||
      lower.startsWith("www.") ||
      lower.startsWith("#") ||
      token.includes("@") ||
      token.includes("_") ||
      token.includes("/") ||
      /^\d+([.,]\d+)*$/.test(token)
    );
  }

  function transliterateWord(raw) {
    const lead = (raw.match(/^[^\w]+/) || [""])[0];
    const trail = (raw.match(/[^\w]+$/) || [""])[0];
    const core = raw.slice(lead.length, raw.length - trail.length);
    if (!core || shouldPreserveRaw(raw)) return raw;

    const lower = core.toLowerCase();
    if (lexicon[lower]) return lead + lexicon[lower] + trail;
    if (keepEnglish.has(lower)) return raw;

    let out = "";
    let i = 0;
    let prevCons = false;
    while (i < lower.length) {
      const s3 = lower.slice(i, i + 3);
      const s2 = lower.slice(i, i + 2);
      const c1 = lower[i];

      if (s3 === "ksh" || s3 === "kkh") { out += "ক্ষ"; prevCons = true; i += 3; continue; }
      if (s3 === "chh") { out += "ছ"; prevCons = true; i += 3; continue; }
      if (s3 === "cch") { out += "চ্ছ"; prevCons = true; i += 3; continue; }
      if (s3 === "str") { out += "স্ত্র"; prevCons = true; i += 3; continue; }

      if (s2 === "aa") { out += prevCons ? "া" : "আ"; prevCons = false; i += 2; continue; }
      if (s2 === "ee" || s2 === "ii") { out += prevCons ? "ী" : "ঈ"; prevCons = false; i += 2; continue; }
      if (s2 === "oo") { out += prevCons ? "ূ" : "ঊ"; prevCons = false; i += 2; continue; }
      if (s2 === "ou") { out += prevCons ? "ৌ" : "ঔ"; prevCons = false; i += 2; continue; }
      if (s2 === "oi") { out += prevCons ? "ৈ" : "ঐ"; prevCons = false; i += 2; continue; }

      const cons2 = {
        kh: "খ", gh: "ঘ", ng: "ং", ch: "চ", jh: "ঝ", th: "থ",
        dh: "ধ", ph: "ফ", bh: "ভ", sh: "শ", nt: "ন্ত", nd: "ন্দ", st: "স্ত"
      };
      if (cons2[s2]) {
        out += cons2[s2];
        prevCons = s2 !== "ng";
        i += 2;
        continue;
      }

      if (c1 === "a") { out += prevCons ? "া" : "আ"; prevCons = false; i++; continue; }
      if (c1 === "i") { out += prevCons ? "ি" : "ই"; prevCons = false; i++; continue; }
      if (c1 === "u") { out += prevCons ? "ু" : "উ"; prevCons = false; i++; continue; }
      if (c1 === "e") { out += prevCons ? "ে" : "এ"; prevCons = false; i++; continue; }
      if (c1 === "o") { out += prevCons ? (i === lower.length - 1 ? "ো" : "") : "অ"; prevCons = false; i++; continue; }

      const cons1 = {
        k: "ক", c: "ক", q: "ক", g: "গ", j: "জ", z: "জ", t: "ত", d: "দ",
        n: "ন", p: "প", f: "ফ", b: "ব", v: "ভ", m: "ম", r: "র", l: "ল",
        s: "স", h: "হ", w: "ও", y: "য়"
      };
      out += cons1[c1] || c1;
      prevCons = c1 !== "w";
      i++;
    }
    return lead + out + trail;
  }

  function convertSentence(text) {
    const tokens = text.trim().split(/\s+/).filter(Boolean);
    const out = [];
    for (let i = 0; i < tokens.length; i++) {
      const tok = tokens[i];
      const lower = tok.toLowerCase();
      if (i + 1 < tokens.length && tokens[i + 1].toLowerCase() === "e") {
        if (lower === "office") { out.push("অফিসে"); i++; continue; }
        if (lower === "class") { out.push("ক্লাসে"); i++; continue; }
        if (lower === "basha" || lower === "basa") { out.push("বাসায়"); i++; continue; }
        if (lower === "whatsapp") { out.push("WhatsApp-এ"); i++; continue; }
      }
      if (lower === "meeting" && (out[out.length - 1] === "অফিসে" || tokens.some((t) => t.toLowerCase() === "ache"))) {
        out.push("মিটিং");
        continue;
      }
      out.push(transliterateWord(tok));
    }
    return out.join(" ");
  }

  const input = document.getElementById("banglishInput");
  const output = document.getElementById("banglaOutput");
  if (input && output) {
    const update = () => {
      output.textContent = input.value.trim() ? convertSentence(input.value) : "এখানে বাংলা আউটপুট দেখাবে...";
    };
    input.addEventListener("input", update);
    document.querySelectorAll(".demo-chips .chip").forEach((btn) => {
      btn.addEventListener("click", () => {
        input.value = btn.getAttribute("data-sample") || "";
        update();
      });
    });
    update();
  }
})();
