const EXT_TYPES = new Set([
  "zip", "7z", "rar", "tar", "gz", "xz", "zst", "bz2", "iso",
  "apk", "pdf", "epub", "mp4", "mkv", "webm", "m4a", "mp3", "flac", "m3u8", "mpd"
]);

function isAttachment(headers) {
  for (const h of headers || []) {
    if (h.name.toLowerCase() === "content-disposition" && /attachment/i.test(h.value || "")) {
      return true;
    }
  }
  return false;
}

function headerValue(headers, name) {
  const lower = name.toLowerCase();
  const found = (headers || []).find((h) => h.name.toLowerCase() === lower);
  return found ? found.value : "";
}

browser.webRequest.onHeadersReceived.addListener(
  (details) => {
    if (details.method !== "GET" || details.type !== "main_frame") return {};
    if (!isAttachment(details.responseHeaders)) return {};
    const mime = headerValue(details.responseHeaders, "content-type");
    browser.runtime.sendNativeMessage("skink_capture", {
      type: "download",
      url: details.url,
      mimeType: mime,
      tabId: details.tabId,
      originUrl: details.originUrl || ""
    });
    return { cancel: true };
  },
  { urls: ["http://*/*", "https://*/*"], types: ["main_frame"] },
  ["blocking", "responseHeaders"]
);

const GRAB_CHUNK_CHARS = 200000;

function sendGrabFailure(url, error) {
  browser.runtime.sendNativeMessage("skink_capture", {
    type: "grabPage",
    ok: false,
    url: url || "",
    error: String(error || "Page grab failed")
  });
}

async function sendGrabPayload(payload, fallbackUrl) {
  if (!payload || payload.type !== "grabPage" || !payload.ok || !payload.html) {
    sendGrabFailure((payload && payload.url) || fallbackUrl, (payload && payload.error) || "Empty page response");
    return;
  }
  const html = payload.html;
  const grabId = Date.now().toString(36) + "-" + Math.random().toString(36).slice(2);
  try {
    await browser.runtime.sendNativeMessage("skink_capture", {
      type: "grabPageStart",
      grabId: grabId,
      url: payload.url || fallbackUrl || "",
      title: payload.title || "",
      length: html.length,
      assets: payload.assets || []
    });
    let seq = 0;
    let start = 0;
    while (start < html.length) {
      let end = Math.min(start + GRAB_CHUNK_CHARS, html.length);
      if (end < html.length) {
        const code = html.charCodeAt(end - 1);
        if (code >= 0xd800 && code <= 0xdbff) end += 1;
      }
      await browser.runtime.sendNativeMessage("skink_capture", {
        type: "grabPageChunk",
        grabId: grabId,
        seq: seq,
        chunk: html.slice(start, end)
      });
      seq += 1;
      start = end;
    }
    await browser.runtime.sendNativeMessage("skink_capture", {
      type: "grabPageEnd",
      grabId: grabId,
      total: seq
    });
  } catch (err) {
    sendGrabFailure(payload.url || fallbackUrl, err);
  }
}

if (browser.browserAction && browser.browserAction.onClicked) {
  browser.browserAction.onClicked.addListener((tab) => {
    if (!tab || tab.id == null) return;
    browser.tabs
      .sendMessage(tab.id, { type: "grabRenderedPage" })
      .then((response) => sendGrabPayload(response, tab.url || ""))
      .catch((err) => sendGrabFailure(tab.url || "", err));
  });
}

if (browser.contextMenus && browser.contextMenus.create) {
  try {
    browser.contextMenus.create({
      id: "skink-download-blob-media",
      title: "Download media",
      contexts: ["video", "audio", "image", "link"]
    });
    browser.contextMenus.create({
      id: "skink-retry-failed-blob",
      title: "Retry last failed media download",
      contexts: ["page"]
    });
  } catch (e) {}
  browser.contextMenus.onClicked.addListener((info, tab) => {
    if (!tab || tab.id == null) return;
    if (info.menuItemId === "skink-download-blob-media") {
      const url = info.srcUrl || info.linkUrl || "";
      browser.tabs.sendMessage(tab.id, { type: "downloadBlobMedia", url: url }).catch(() => {});
    } else if (info.menuItemId === "skink-retry-failed-blob") {
      browser.tabs.sendMessage(tab.id, { type: "retryFailedBlob" }).catch(() => {});
    }
  });
}

browser.runtime.onMessage.addListener((msg, sender, sendResponse) => {
  if (!msg) return;
  if (msg.type === "blobStart" || msg.type === "blobChunk" || msg.type === "blobEnd" || msg.type === "blobError") {
    browser.runtime
      .sendNativeMessage("skink_capture", {
        type: msg.type,
        blobId: msg.blobId || "",
        url: msg.url || "",
        filename: msg.filename || "",
        mimeType: msg.mimeType || "",
        size: msg.size || -1,
        seq: msg.seq || 0,
        chunk: msg.chunk || "",
        total: msg.total || 0,
        error: msg.error || "",
        pageTitle: msg.pageTitle || "",
        referrer: msg.referrer || "",
        tabId: sender && sender.tab ? sender.tab.id : -1
      })
      .then((resp) => sendResponse((resp && typeof resp === "object") ? resp : { ok: true }))
      .catch((err) => sendResponse({ ok: false, error: String(err) }));
    return true;
  }
  if (!msg.url) return;
  if (msg.type === "faviconCandidates") {
    browser.runtime.sendNativeMessage("skink_capture", {
      type: "faviconCandidates",
      url: msg.url,
      icons: Array.isArray(msg.icons) ? msg.icons : [],
      tabId: sender && sender.tab ? sender.tab.id : -1
    });
    return;
  }
  if (msg.type === "clickDownload" || msg.type === "mediaCaptured") {
    browser.runtime.sendNativeMessage("skink_capture", {
      type: msg.type,
      url: msg.url,
      pageTitle: msg.pageTitle || "",
      referrer: msg.referrer || "",
      tabId: sender && sender.tab ? sender.tab.id : -1
    });
  }
});
