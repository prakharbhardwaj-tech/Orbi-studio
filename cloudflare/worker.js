// ORBI Studio Cloudflare Worker — serves web/ PWA and injects latest GitHub Release meta tag.
const GITHUB_LATEST_API =
  "https://api.github.com/repos/prakharbhardwaj-tech/Orbi-studio/releases/latest";

const FALLBACK_META_TAG =
  `<meta id="orbiReleaseMeta" name="orbi-release" content='{"versionCode":21,"versionName":"5.1.0","apkUrl":"https://github.com/prakharbhardwaj-tech/Orbi-studio/releases/download/v5.1.0/ORBI-v5.1.0.apk","notes":"New Orbi Classic preset (pure 3D sphere, zero clutter), 24h backdrop, sleep-wake routine, chai & munch moods, tap/drag gaze, and auto in-app updates."}' />`;

function escapeForSingleQuotedAttr(jsonStr) {
  return jsonStr.replace(/'/g, "\\u0027");
}

function buildMetaTagFromRelease(rel) {
  if (!rel || typeof rel !== "object") return null;
  const tag = String(rel.tag_name || "").trim();
  const cleanVer = tag.replace(/^v/i, "");
  const body = String(rel.body || "");
  const codeMatch = body.match(/orbi-version-code\s*:\s*(\d+)/i);
  const versionCode = codeMatch ? parseInt(codeMatch[1], 10) : 0;

  const assets = Array.isArray(rel.assets) ? rel.assets : [];
  let apkUrl = "";
  for (const asset of assets) {
    const name = String(asset && asset.name || "");
    const url = String(asset && asset.browser_download_url || "").trim();
    if (name.toLowerCase().endsWith(".apk") && url.startsWith("http")) {
      apkUrl = url;
      if (cleanVer && name.includes(cleanVer)) break;
    }
  }
  if (!versionCode || !apkUrl) return null;

  const cleanNotes = body
    .replace(/<!--[\s\S]*?-->/g, "")
    .replace(/\r?\n+/g, " ")
    .replace(/\s{2,}/g, " ")
    .trim() || "Bug fixes and smooth performance improvements.";

  const payload = JSON.stringify({
    versionCode,
    versionName: cleanVer || tag,
    apkUrl,
    notes: cleanNotes,
  });

  return `<meta id="orbiReleaseMeta" name="orbi-release" content='${escapeForSingleQuotedAttr(payload)}' />`;
}

async function getLatestMetaTag() {
  try {
    const res = await fetch(GITHUB_LATEST_API, {
      headers: {
        "Accept": "application/vnd.github+json",
        "User-Agent": "ORBI-Cloudflare-Worker",
      },
      cf: { cacheTtl: 60, cacheEverything: true },
    });
    if (!res.ok) return FALLBACK_META_TAG;
    const data = await res.json();
    return buildMetaTagFromRelease(data) || FALLBACK_META_TAG;
  } catch (_err) {
    return FALLBACK_META_TAG;
  }
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    const isHtmlEntry =
      request.method === "GET" &&
      (url.pathname === "/" || url.pathname === "/index.html");

    if (!isHtmlEntry) {
      return env.ASSETS.fetch(request);
    }

    const [assetRes, metaTag] = await Promise.all([
      env.ASSETS.fetch(request),
      getLatestMetaTag(),
    ]);

    const contentType = assetRes.headers.get("content-type") || "";
    if (!assetRes.ok || !contentType.includes("text/html")) {
      return assetRes;
    }

    let html = await assetRes.text();
    const metaRe = /<meta[^>]*name=["']orbi-release["'][^>]*\/?>/i;
    if (metaRe.test(html)) {
      html = html.replace(metaRe, () => metaTag);
    } else if (/<\/head>/i.test(html)) {
      html = html.replace(/<\/head>/i, () => `  ${metaTag}\n</head>`);
    }

    const headers = new Headers(assetRes.headers);
    headers.set("content-type", "text/html; charset=utf-8");
    headers.set("cache-control", "no-store, max-age=0");

    return new Response(html, {
      status: assetRes.status,
      headers,
    });
  },
};
