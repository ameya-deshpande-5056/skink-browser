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

if (browser.browserAction && browser.browserAction.onClicked) {
  browser.browserAction.onClicked.addListener((tab) => {
    if (!tab || tab.id == null) return;
    browser.tabs
      .sendMessage(tab.id, { type: "grabRenderedPage" })
      .then((response) => {
        browser.runtime.sendNativeMessage(
          "skink_capture",
          response || { type: "grabPage", ok: false, url: tab.url || "", error: "Empty page response" }
        );
      })
      .catch((err) => {
        browser.runtime.sendNativeMessage("skink_capture", {
          type: "grabPage",
          ok: false,
          url: tab.url || "",
          error: String(err)
        });
      });
  });
}

browser.runtime.onMessage.addListener((msg, sender) => {
  if (!msg || !msg.url) return;
  if (msg.type === "clickDownload" || msg.type === "mediaCaptured") {
    browser.runtime.sendNativeMessage("skink_capture", {
      type: msg.type,
      url: msg.url,
      pageTitle: msg.pageTitle || "",
      referrer: msg.referrer || "",
      tabId: sender.tab ? sender.tab.id : -1
    });
  }
});
