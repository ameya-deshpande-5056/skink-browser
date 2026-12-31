(() => {
  const DOWNLOAD_EXTS = /\.(zip|7z|rar|tar|gz|xz|zst|bz2|iso|apk|pdf|epub|mp4|mkv|webm|m4a|mp3|flac)$/i;

  document.addEventListener(
    "click",
    (e) => {
      const a = e.target && e.target.closest ? e.target.closest("a[href]") : null;
      if (!a) return;
      const href = a.href || "";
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

  function reportMedia(src) {
    if (!src || (!src.startsWith("http") && !src.startsWith("blob:"))) return;
    browser.runtime.sendMessage({
      type: "mediaCaptured",
      url: src,
      pageTitle: document.title || "",
      referrer: location.href
    });
  }

  ["play", "loadedmetadata"].forEach((evt) => {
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
})();
