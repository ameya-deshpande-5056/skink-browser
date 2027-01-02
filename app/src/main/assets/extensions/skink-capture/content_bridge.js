(() => {
  const DOWNLOAD_EXTS = /\.(zip|7z|rar|tar|gz|xz|zst|bz2|iso|apk|pdf|epub|mp4|mkv|webm|m4a|mp3|flac)$/i;

  const BLOB_CHUNK_BYTES = 65536;

  function blobToBase64(blob) {
    return new Promise((resolve, reject) => {
      const reader = new FileReader();
      reader.onload = () => {
        const result = String(reader.result || "");
        const comma = result.indexOf(",");
        resolve(comma >= 0 ? result.slice(comma + 1) : "");
      };
      reader.onerror = () => reject(reader.error || new Error("Cannot read blob"));
      reader.readAsDataURL(blob);
    });
  }

  function sanitizeName(raw) {
    return String(raw || "")
      .replace(/[\\/:*?"<>|\x00-\x1f]/g, "_")
      .replace(/\.\./g, "")
      .trim();
  }

  function extensionForMime(mime) {
    const clean = String(mime || "").split(";")[0].trim().toLowerCase();
    const map = {
      "video/mp4": "mp4", "video/webm": "webm", "video/x-matroska": "mkv",
      "video/quicktime": "mov", "video/mp2t": "ts", "audio/mp4": "m4a",
      "audio/x-m4a": "m4a", "audio/mpeg": "mp3", "audio/opus": "opus",
      "audio/ogg": "ogg", "audio/flac": "flac", "audio/wav": "wav",
      "audio/aac": "aac", "application/pdf": "pdf", "application/zip": "zip",
      "image/png": "png", "image/jpeg": "jpg", "image/webp": "webp", "image/gif": "gif"
    };
    return map[clean] || "";
  }

  function forwardToSkink(msg) {
    return browser.runtime.sendMessage(msg).catch((err) => ({ ok: false, error: String(err || "Native messaging failed") }));
  }

  let lastFailedBlob = null;


  function isPermanentBlobError(err) {
    const msg = String((err && err.message) || err || "").toLowerCase();
    return msg.indexOf("empty blob") >= 0;
  }

  async function fetchBlobWithRetry(url) {
    let lastErr = null;
    for (let attempt = 0; attempt < 2; attempt++) {
      try {
        const response = await fetch(url);
        if (!response.ok) throw new Error("HTTP " + response.status);
        const blob = await response.blob();
        if (!blob || blob.size === 0) throw new Error("Empty blob");
        return blob;
      } catch (err) {
        lastErr = err;
        if (isPermanentBlobError(err)) throw err;
        if (attempt === 0) await new Promise((r) => setTimeout(r, 400));
      }
    }
    throw lastErr || new Error("Blob fetch failed");
  }

  async function sendBlobDownload(url, suggestedName) {
    const blobId = Date.now().toString(36) + "-" + Math.random().toString(36).slice(2);
    const pageTitle = document.title || "";
    removeBlobRetryToast();
    try {
      const blob = await fetchBlobWithRetry(url);
      const mimeType = blob.type || "";
      const ext = extensionForMime(mimeType);
      let name = sanitizeName(suggestedName);
      if (!name) {
        const base = sanitizeName(pageTitle).slice(0, 80) || "download";
        name = base + "." + (ext || "bin");
      } else if (ext && name.indexOf(".") < 0) {
        name = name + "." + ext;
      }
      await forwardToSkink({
        type: "blobStart",
        blobId: blobId,
        url: url,
        filename: name,
        mimeType: mimeType,
        size: blob.size,
        pageTitle: pageTitle,
        referrer: location.href
      });
      let seq = 0;
      for (let offset = 0; offset < blob.size; offset += BLOB_CHUNK_BYTES) {
        const slice = blob.slice(offset, offset + BLOB_CHUNK_BYTES);
        const chunk = await blobToBase64(slice);
        await forwardToSkink({ type: "blobChunk", blobId: blobId, seq: seq, chunk: chunk });
        seq += 1;
      }
      const endResp = await forwardToSkink({ type: "blobEnd", blobId: blobId, total: seq });
      if (endResp && endResp.ok === false) {
        throw new Error(endResp.error || "Blob assembly failed")
      }
      lastFailedBlob = null;
    } catch (err) {
      const raw = String((err && err.message) || err || "Blob fetch failed");
      const message = /empty blob|fetch|network|failed to fetch/i.test(raw)
        ? "This media uses streaming or DRM and cannot be downloaded."
        : raw;
      lastFailedBlob = { url: url, suggestedName: suggestedName || "" };
      await forwardToSkink({
        type: "blobError",
        blobId: blobId,
        url: url,
        error: message
      });
      lastFailedBlob = { url: url, suggestedName: suggestedName || "" };
    }
  }

  document.addEventListener(
    "click",
    (e) => {
      const a = e.target && e.target.closest ? e.target.closest("a[href]") : null;
      if (!a) return;
      const href = a.href || "";
      if (href.startsWith("blob:")) {
        e.preventDefault();
        e.stopImmediatePropagation();
        sendBlobDownload(href, a.getAttribute("download") || "");
        return;
      }
      if (!href.startsWith("http://") && !href.startsWith("https://") && !href.startsWith("magnet:?")) return;
      if (a.hasAttribute("download") || DOWNLOAD_EXTS.test(href.split("?")[0]) || href.startsWith("magnet:?")) {
        e.preventDefault();
        e.stopImmediatePropagation();
        browser.runtime.sendMessage({
          type: "clickDownload",
          url: href,
          pageTitle: document.title || "",
          referrer: location.href
        });
      }
    },
    true
  );

  function downloadBlobMediaFromUrl(url) {
    const target = url || "";
    if (target.startsWith("blob:")) {
      sendBlobDownload(target, "");
      return true;
    }
    if (target.startsWith("http://") || target.startsWith("https://")) {
      browser.runtime.sendMessage({
        type: "clickDownload",
        url: target,
        pageTitle: document.title || "",
        referrer: location.href
      });
      return true;
    }
    const media = Array.from(document.querySelectorAll("video,audio")).find((m) => {
      const src = m.currentSrc || m.src || "";
      return src.startsWith("blob:");
    });
    if (media) {
      sendBlobDownload(media.currentSrc || media.src, "");
      return true;
    }
    return false;
  }

  function retryFailedBlob() {
    if (!lastFailedBlob || !lastFailedBlob.url) return false;
    sendBlobDownload(lastFailedBlob.url, lastFailedBlob.suggestedName || "");
    return true;
  }



  browser.runtime.onMessage.addListener((msg) => {
    if (!msg) return;
    if (msg.type === "downloadBlobMedia") {
      downloadBlobMediaFromUrl(msg.url || "");
      return;
    }
    if (msg.type === "retryFailedBlob") {
      retryFailedBlob();
      return;
    }

    if (msg.type !== "grabRenderedPage") return;
    const assets = [];
    const seen = new Set();
    const add = (raw) => {
      if (!raw) return;
      try {
        const abs = new URL(raw, location.href).href.split("#")[0];
        if (!abs.startsWith("http://") && !abs.startsWith("https://")) return;
        if (seen.has(abs)) return;
        seen.add(abs);
        assets.push(abs);
      } catch (e) {}
    };
    document.querySelectorAll("img,source,video,audio,script,link,iframe,embed,object").forEach((el) => {
      ["src", "href", "poster", "data"].forEach((attr) => {
        const v = el.getAttribute(attr);
        if (v) add(v);
      });
      if (el.currentSrc) add(el.currentSrc);
      const srcset = el.getAttribute("srcset") || "";
      srcset.split(",").forEach((part) => add(part.trim().split(/\s+/)[0]));
    });
    const html = "<!DOCTYPE html>\n" + document.documentElement.outerHTML;
    return Promise.resolve({
      type: "grabPage",
      ok: true,
      url: location.href,
      title: document.title || "",
      html: html,
      assets: assets
    });
  });

  const MEDIA_LONG_PRESS_MS = 600;
  const MEDIA_MOVE_TOLERANCE = 12;
  let lastMediaBlobAt = 0;

  function composedPathNodes(target) {
    try {
      if (target && typeof target.composedPath === "function") return target.composedPath();
    } catch (e) {}
    return target ? [target] : [];
  }

  function blobMediaFor(target) {
    const nodes = composedPathNodes(target);
    let media = null;
    for (const n of nodes) {
      if (n && (n.tagName === "VIDEO" || n.tagName === "AUDIO")) { media = n; break; }
      if (n && typeof n.closest === "function") {
        const m = n.closest("video,audio");
        if (m) { media = m; break; }
      }
    }
    if (!media) {
      media = target && target.closest ? target.closest("video,audio") : null;
    }
    if (!media || (media.tagName !== "VIDEO" && media.tagName !== "AUDIO")) return null;
    const src = media.currentSrc || media.src || "";
    if (!src.startsWith("blob:")) return null;
    return { media: media, src: src };
  }

  function triggerBlobMediaDownload(target) {
    const found = blobMediaFor(target);
    if (!found) return false;
    const now = Date.now();
    if (now - lastMediaBlobAt < 1000) return true;
    lastMediaBlobAt = now;
    sendBlobDownload(found.src, "");
    return true;
  }

  document.addEventListener("contextmenu", (e) => {
    if (triggerBlobMediaDownload(e.target)) {
      e.preventDefault();
    }
  }, true);

  let mediaPressTimer = null;
  let mediaPressStart = null;

  function cancelMediaPress() {
    if (mediaPressTimer !== null) {
      clearTimeout(mediaPressTimer);
      mediaPressTimer = null;
    }
    mediaPressStart = null;
  }

  document.addEventListener("touchstart", (e) => {
    if (!e.touches || e.touches.length !== 1) return;
    const found = blobMediaFor(e.target);
    if (!found) return;
    cancelMediaPress();
    const touch = e.touches[0];
    mediaPressStart = { x: touch.clientX, y: touch.clientY, target: found.media };
    const target = found.media;
    mediaPressTimer = setTimeout(() => {
      mediaPressTimer = null;
      mediaPressStart = null;
      triggerBlobMediaDownload(target);
    }, MEDIA_LONG_PRESS_MS);
  }, { capture: true, passive: true });

  document.addEventListener("touchmove", (e) => {
    if (!mediaPressStart || !e.touches || e.touches.length === 0) return;
    const touch = e.touches[0];
    const dx = touch.clientX - mediaPressStart.x;
    const dy = touch.clientY - mediaPressStart.y;
    if (Math.sqrt(dx * dx + dy * dy) > MEDIA_MOVE_TOLERANCE) cancelMediaPress();
  }, { capture: true, passive: true });

  ["touchend", "touchcancel"].forEach((evt) => {
    document.addEventListener(evt, cancelMediaPress, { capture: true, passive: true });
  });

  function reportMedia(src) {
    if (!src || !src.startsWith("http")) return;
    browser.runtime.sendMessage({
      type: "mediaCaptured",
      url: src,
      pageTitle: document.title || "",
      referrer: location.href
    });
  }


  ["play", "loadedmetadata", "loadeddata"].forEach((evt) => {
    document.addEventListener(
      evt,
      (e) => {
        const t = e.target;
        if (t && (t.tagName === "VIDEO" || t.tagName === "AUDIO")) {
          reportMedia(t.currentSrc || t.src);
        }
      },
      true
    );
  });

  function reportFaviconCandidates() {
    try {
      const url = location.href || "";
      if (!url.startsWith("http://") && !url.startsWith("https://")) return;
      const seen = new Set();
      const icons = [];
      document.querySelectorAll('link[rel*="icon" i], link[rel="apple-touch-icon-precomposed" i]').forEach((el) => {
        const href = el.getAttribute("href");
        if (!href) return;
        try {
          const abs = new URL(href, url).href;
          if (!abs.startsWith("http://") && !abs.startsWith("https://")) return;
          if (seen.has(abs)) return;
          seen.add(abs);
          icons.push(abs);
        } catch (e) {}
      });
      if (icons.length > 0) {
        browser.runtime.sendMessage({
          type: "faviconCandidates",
          url: url,
          icons: icons.slice(0, 6)
        }).catch(() => {});
      }
    } catch (e) {}
  }

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", reportFaviconCandidates, { once: true });
  } else {
    reportFaviconCandidates();
  }
  window.addEventListener("load", reportFaviconCandidates, { once: true });

})();
