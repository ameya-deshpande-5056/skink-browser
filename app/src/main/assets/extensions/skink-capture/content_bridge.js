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

  browser.runtime.onMessage.addListener((msg) => {
    if (!msg || msg.type !== "grabRenderedPage") return;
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
