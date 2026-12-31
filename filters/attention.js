// Runs only in the optional, ephemeral viewer. Never reads page content or sends data.
(() => {
  "use strict";
  if (window !== window.top || location.protocol !== "https:") return;
  const site = ["youtube.com", "facebook.com", "instagram.com"].find(
    domain => location.hostname === domain || location.hostname.endsWith("." + domain)
  );
  const root = document.documentElement;
  if (!site || !root || document.getElementById("attention-filter")) return;

  const css = {
    "youtube.com": `
      html[data-attention-home] :is(ytd-rich-grid-renderer, ytm-browse, ytm-rich-grid-renderer,
        ytd-browse[page-subtype="home"], ytm-single-column-browse-results-renderer),
      :is(ytd-reel-shelf-renderer, ytm-reel-shelf-renderer, ytd-rich-shelf-renderer[is-shorts],
        ytm-shorts-lockup-view-model, yt-shorts-lockup-view-model, a[href^="/shorts/"],
        ytd-watch-next-secondary-results-renderer, ytm-item-section-renderer[section-identifier="related-items"],
        #related, .ytp-endscreen-content, .ytp-ce-element) { display: none !important; }`,
    "facebook.com": `
      html[data-attention-home] :is([role="feed"], [data-pagelet^="FeedUnit"], #m_news_feed_stream,
        #feed_stream, [data-pagelet="Stories"], [role="main"] [role="article"]),
      :is(a[href^="/reel/"], a[href^="/reels/"], [data-pagelet*="Reels"]) { display: none !important; }`,
    "instagram.com": `
      html[data-attention-home] :is(main article, [role="main"] article, main [role="feed"]),
      :is(a[href^="/reel/"], a[href^="/reels/"]) { display: none !important; }`
  };
  const style = document.createElement("style");
  style.id = "attention-filter";
  style.textContent = css[site] + `
    html[data-attention-short] body > :not(#attention-pause) { display: none !important; }
    #attention-pause {
      position: fixed; inset: 0; z-index: 2147483647; display: grid; place-content: center;
      text-align: center; padding: 24px; background: #f6f7ef; color: #103f42;
      font: 600 18px/1.5 system-ui, sans-serif;
    }
    #attention-pause a { color: #126a65; padding: 16px; }`;
  (document.head || root).appendChild(style);

  const pause = document.createElement("div");
  pause.id = "attention-pause";
  pause.setAttribute("role", "status");
  const vi = navigator.language.toLowerCase().startsWith("vi");
  pause.append(vi ? "Attention · Đã ẩn video ngắn" : "Attention · Short videos are hidden");
  const home = document.createElement("a");
  home.href = "/";
  home.textContent = vi ? "Về trang chủ" : "Go home";
  pause.append(home);

  function refresh() {
    const path = location.pathname.toLowerCase();
    const blocked = site === "youtube.com"
      ? /^\/(?:feed\/)?shorts(?:\/|$)/.test(path)
      : /^\/(?:[\w.-]+\/)?reels?(?:\/|$)/.test(path);
    const feed = path === "/" ||
      (site === "youtube.com" && path === "/feed/home") ||
      (site === "facebook.com" && /^\/(?:home\.php|feeds?)\/?$/.test(path));
    root.toggleAttribute("data-attention-home", feed);
    root.toggleAttribute("data-attention-short", blocked);
    if (blocked) {
      if (document.body && !pause.isConnected) document.body.appendChild(pause);
      document.querySelectorAll("video, audio").forEach(media => {
        if (!media.paused) media.pause();
      });
    } else if (pause.isConnected) {
      pause.remove();
    }
  }

  document.addEventListener("play", event => {
    if (root.hasAttribute("data-attention-short") && event.target instanceof HTMLMediaElement) {
      event.target.pause();
    }
  }, true);
  // CSS applies to newly inserted cards. Observe route changes without replacing site functions.
  let previous = location.pathname;
  function checkRoute() {
    if (previous !== location.pathname || !style.isConnected ||
        (root.hasAttribute("data-attention-short") && !pause.isConnected)) {
      previous = location.pathname;
      if (!style.isConnected) (document.head || root).appendChild(style);
      refresh();
    }
  }
  new MutationObserver(checkRoute).observe(root, { childList: true, subtree: true });
  window.addEventListener("popstate", refresh);
  window.addEventListener("pageshow", refresh);
  window.setInterval(checkRoute, 400);
  refresh();
})();
