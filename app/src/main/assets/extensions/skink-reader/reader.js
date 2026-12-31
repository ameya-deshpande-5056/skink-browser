(() => {
  if (window.__skinkReaderHooked) return;
  window.__skinkReaderHooked = true;

  function extractArticle() {
    const article =
      document.querySelector("article") ||
      document.querySelector("main") ||
      document.body;
    if (!article) return { title: document.title, paragraphs: [] };
    const blocks = Array.from(article.querySelectorAll("h1,h2,h3,p,li,blockquote"))
      .map((el) => (el.innerText || "").trim())
      .filter((t) => t.length > 25);
    return {
      title: document.title || "",
      paragraphs: blocks.slice(0, 200)
    };
  }

  browser.runtime.onMessage.addListener((msg) => {
    if (msg && msg.type === "skink:extractReader") {
      return Promise.resolve(extractArticle());
    }
    return false;
  });
})();
