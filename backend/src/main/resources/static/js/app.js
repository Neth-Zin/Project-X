const $ = (id) => document.getElementById(id);
const state = { me: null, feed: "all", ptab: "user", etab: "foryou", ntab: "all", replyTo: null, media: null, timer: null, avatars: {}, editUser: null };

/* ---------- icons ---------- */
function svg(inner) {
  return '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">' + inner + "</svg>";
}
const ICONS = {
  home: svg('<path d="M3 9l9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"/><polyline points="9 22 9 12 15 12 15 22"/>'),
  search: svg('<circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/>'),
  bell: svg('<path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"/><path d="M13.73 21a2 2 0 0 1-3.46 0"/>'),
  mail: svg('<path d="M4 4h16a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z"/><polyline points="22,6 12,13 2,6"/>'),
  bookmark: svg('<path d="M19 21l-7-5-7 5V5a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2z"/>'),
  user: svg('<path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/>'),
  image: svg('<rect x="3" y="3" width="18" height="18" rx="2" ry="2"/><circle cx="8.5" cy="8.5" r="1.5"/><polyline points="21 15 16 10 5 21"/>'),
  back: svg('<line x1="19" y1="12" x2="5" y2="12"/><polyline points="12 19 5 12 12 5"/>'),
  reply: svg('<path d="M21 11.5a8.38 8.38 0 0 1-.9 3.8 8.5 8.5 0 0 1-7.6 4.7 8.38 8.38 0 0 1-3.8-.9L3 21l1.9-5.7a8.38 8.38 0 0 1-.9-3.8 8.5 8.5 0 0 1 4.7-7.6 8.38 8.38 0 0 1 3.8-.9h.5a8.48 8.48 0 0 1 8 8v.5z"/>'),
  repost: svg('<polyline points="17 1 21 5 17 9"/><path d="M3 11V9a4 4 0 0 1 4-4h14"/><polyline points="7 23 3 19 7 15"/><path d="M21 13v2a4 4 0 0 1-4 4H3"/>'),
  heart: svg('<path d="M20.84 4.61a5.5 5.5 0 0 0-7.78 0L12 5.67l-1.06-1.06a5.5 5.5 0 0 0-7.78 7.78l1.06 1.06L12 21.23l7.78-7.78 1.06-1.06a5.5 5.5 0 0 0 0-7.78z"/>'),
};
document.querySelectorAll("[data-i]").forEach((e) => { e.innerHTML = ICONS[e.dataset.i]; });

const NOTIF_TEXT = { LIKE: "liked your post", REPOST: "reposted your post", REPLY: "replied to your post", FOLLOW: "followed you" };
const NOTIF_ICON = { LIKE: "heart", REPOST: "repost", REPLY: "reply", FOLLOW: "user" };
const EXPLORE_TABS = [["foryou", "Discover"], ["trending", "Trending"], ["news", "News"], ["sports", "Sports"], ["entertainment", "Entertainment"]];

/* ---------- helpers ---------- */
async function api(path, method = "GET", body) {
  const opts = { method, headers: {} };
  if (body instanceof FormData) {
    opts.body = body;
  } else if (body) {
    opts.headers["Content-Type"] = "application/json";
    opts.body = JSON.stringify(body);
  }
  const res = await fetch(path, opts);
  const text = await res.text();
  let data = text;
  try { data = JSON.parse(text); } catch (e) {}
  return { ok: res.ok, status: res.status, data };
}

function errText(r) {
  return typeof r.data === "string" && r.data ? r.data : "Something went wrong (" + r.status + ")";
}

function el(tag, cls, text) {
  const e = document.createElement(tag);
  if (cls) e.className = cls;
  if (text !== undefined) e.textContent = text;
  return e;
}

function hue(name) {
  let h = 0;
  for (const c of name) h = (h * 31 + c.charCodeAt(0)) % 360;
  return h;
}

function debounce(fn, ms) {
  let t;
  return (...args) => { clearTimeout(t); t = setTimeout(() => fn(...args), ms); };
}

function letterAvatar(username, cls) {
  const a = el("div", cls, username.charAt(0).toUpperCase());
  const h = hue(username);
  a.style.background = "linear-gradient(135deg, hsl(" + h + ",55%,48%), hsl(" + ((h + 40) % 360) + ",55%,36%))";
  return a;
}

// shows the uploaded profile photo when the user has one, otherwise a colored letter
function avatar(username, size) {
  const cls = "avatar" + (size ? " " + size : "");
  const ver = state.avatars[username];
  if (ver) {
    const img = el("img", cls);
    img.src = "/api/users/" + encodeURIComponent(username) + "/image/avatar?v=" + ver;
    img.alt = username;
    img.onerror = () => img.replaceWith(letterAvatar(username, cls));
    return img;
  }
  return letterAvatar(username, cls);
}

function timeAgo(iso) {
  const s = Math.floor((Date.now() - new Date(iso)) / 1000);
  if (s < 60) return Math.max(s, 0) + "s";
  if (s < 3600) return Math.floor(s / 60) + "m";
  if (s < 86400) return Math.floor(s / 3600) + "h";
  return new Date(iso).toLocaleDateString(undefined, { month: "short", day: "numeric" });
}

// turns #hashtags and @mentions into links; everything else stays plain text (safe)
function renderText(str) {
  const box = el("div", "text");
  str.split(/(#[\p{L}\p{M}\p{N}_]+|@[A-Za-z0-9_]+)/gu).forEach((part) => {
    if (!part) return;
    if (/^#[\p{L}\p{M}\p{N}_]+$/u.test(part)) {
      const a = el("a", "tag", part);
      a.href = "#/search/" + encodeURIComponent(part);
      box.appendChild(a);
    } else if (/^@[A-Za-z0-9_]+$/.test(part)) {
      const a = el("a", "tag", part);
      a.href = "#/profile/" + encodeURIComponent(part.slice(1));
      box.appendChild(a);
    } else {
      box.appendChild(document.createTextNode(part));
    }
  });
  return box;
}

function actBtn(cls, icon, count, onClick) {
  const b = el("button", "act " + cls);
  b.innerHTML = icon;                                   // constant SVG only
  b.appendChild(el("span", "", count ? String(count) : ""));
  b.onclick = (e) => { e.stopPropagation(); onClick(); };
  return b;
}

async function toggle(id, what) {
  await api("/api/posts/" + id + "/" + what, "POST");
  route();
}

/* ---------- post cards ---------- */
function renderMedia(p) {
  const url = "/api/posts/" + p.id + "/media";
  if (p.mediaType === "video") {
    const v = el("video", "post-img");
    v.src = url;
    v.controls = true;
    v.preload = "metadata";
    v.playsInline = true;
    return v;
  }
  const img = el("img", "post-img");
  img.src = url;
  img.loading = "lazy";
  img.alt = "Post image";
  return img;
}

function renderPost(p, big) {
  const card = el("article", "post" + (big ? " big" : ""));
  card.appendChild(avatar(p.username));

  const body = el("div", "post-body");
  const head = el("div", "post-head");
  const name = el("a", "name", p.name);
  name.href = "#/profile/" + encodeURIComponent(p.username);
  head.append(name, el("span", "handle", "@" + p.username),
              el("span", "dot", "·"), el("span", "time", timeAgo(p.createdAt)));

  if (state.me && state.me.id === p.userId) {
    const del = el("button", "icon-btn danger", "Delete");
    del.onclick = async (e) => {
      e.stopPropagation();
      if (!confirm("Delete this post (and its replies)?")) return;
      await api("/api/posts/" + p.id, "DELETE");
      if (location.hash === "#/post/" + p.id) history.back(); else route();
    };
    head.appendChild(del);
  }
  body.appendChild(head);

  if (p.parentUsername) {
    const r = el("div", "replying", "Replying to ");
    const a = el("a", "tag", "@" + p.parentUsername);
    a.href = "#/profile/" + encodeURIComponent(p.parentUsername);
    r.appendChild(a);
    body.appendChild(r);
  }

  body.appendChild(renderText(p.content));
  if (p.mediaType) body.appendChild(renderMedia(p));

  const actions = el("div", "actions");
  actions.append(
    actBtn("reply", ICONS.reply, p.replyCount, () => { location.hash = "#/post/" + p.id; }),
    actBtn("repost" + (p.repostedByMe ? " on" : ""), ICONS.repost, p.repostCount, () => toggle(p.id, "repost")),
    actBtn("like" + (p.likedByMe ? " on" : ""), ICONS.heart, p.likeCount, () => toggle(p.id, "like")),
    actBtn("bm" + (p.bookmarkedByMe ? " on" : ""), ICONS.bookmark, 0, () => toggle(p.id, "bookmark"))
  );
  body.appendChild(actions);

  card.appendChild(body);
  card.onclick = (e) => { if (!e.target.closest("a,button,video")) location.hash = "#/post/" + p.id; };
  return card;
}

function renderPosts(box, posts, emptyMsg) {
  if (posts.length === 0) box.replaceChildren(el("p", "empty", emptyMsg));
  else box.replaceChildren(...posts.map((p) => renderPost(p)));
}

// big featured card used at the top of Explore
function renderHero(p) {
  const hero = el("a", "hero");
  hero.href = "#/post/" + p.id;
  if (p.mediaType === "image") {
    const img = el("img");
    img.src = "/api/posts/" + p.id + "/media";
    img.alt = "";
    hero.appendChild(img);
  } else {
    const h = hue(p.username);
    hero.style.background = "linear-gradient(135deg, hsl(" + h + ",55%,34%), hsl(" + ((h + 60) % 360) + ",55%,18%))";
  }
  const snippet = p.content.length > 110 ? p.content.slice(0, 110) + "…" : p.content;
  const text = el("div", "hero-text");
  text.append(el("span", "hero-tag", "Top post right now"), el("div", "hero-title", snippet),
              el("span", "handle", "by @" + p.username + " · " + p.likeCount + (p.likeCount === 1 ? " like" : " likes")));
  hero.appendChild(text);
  return hero;
}

function userRow(u) {
  const row = el("div", "sugg");
  const who = el("div", "who");
  const link = el("a", "name", u.name);
  link.href = "#/profile/" + encodeURIComponent(u.username);
  who.append(link, el("span", "handle", "@" + u.username));
  row.append(avatar(u.username), who);
  if (state.me && state.me.id !== u.id) {
    const b = el("button", "follow-btn" + (u.followingByMe ? " following" : ""), u.followingByMe ? "Following" : "Follow");
    b.onclick = async () => { await api("/api/users/" + u.id + "/follow", "POST"); route(); };
    row.appendChild(b);
  }
  return row;
}

/* ---------- page chrome ---------- */
function setTabs(list, active, cb) {
  const box = $("tabs");
  box.replaceChildren();
  box.hidden = !list;
  if (!list) return;
  list.forEach(([key, label]) => {
    const b = el("button", "tab" + (key === active ? " active" : ""), label);
    b.onclick = () => cb(key);
    box.appendChild(b);
  });
}

function setCompose(visible, replyTo) {
  state.replyTo = replyTo || null;
  $("compose").hidden = !visible;
  $("content").placeholder = replyTo ? "Write your reply" : "Share something with your orbit";
  $("post-btn").textContent = replyTo ? "Reply" : "Post";
}

function resetPage(title, back) {
  $("page-title").textContent = title;
  $("back-btn").hidden = !back;
  $("profile-head").hidden = true;
  $("search-page").hidden = true;
  setCompose(false);
  setTabs(null);
}

function setBadge(id, n) {
  $(id).textContent = n;
  $(id).hidden = !n;
}

async function refreshBadge() {
  const [n, m] = await Promise.all([api("/api/notifications/unread-count"), api("/api/messages/unread-count")]);
  setBadge("notif-badge", n.ok ? n.data.count : 0);
  setBadge("msg-badge", m.ok ? m.data.count : 0);
}

/* ---------- search (results appear while typing) ---------- */
let searchSeq = 0;

async function fetchSearch(q) {
  const seq = ++searchSeq;
  const [ur, pr] = await Promise.all([
    api("/api/users/search?q=" + encodeURIComponent(q)),
    api("/api/posts?feed=search&q=" + encodeURIComponent(q)),
  ]);
  if (seq !== searchSeq) return null;          // a newer search started, ignore this one
  return { users: ur.ok ? ur.data : [], posts: pr.ok ? pr.data : [] };
}

function paintSearch(box, res) {
  box.replaceChildren();
  if (res.users.length) {
    box.appendChild(el("h3", "section-title", "People"));
    res.users.forEach((u) => { const row = userRow(u); row.classList.add("pad"); box.appendChild(row); });
  }
  box.appendChild(el("h3", "section-title", "Posts"));
  if (res.posts.length) res.posts.forEach((p) => box.appendChild(renderPost(p)));
  else box.appendChild(el("p", "empty", "No posts found."));
}

/* ---------- pages ---------- */
async function showHome() {
  resetPage("Home", false);
  setCompose(true, null);
  setTabs([["all", "Discover"], ["following", "Following"]], state.feed, (k) => { state.feed = k; route(); });
  const r = await api("/api/posts?feed=" + state.feed);
  renderPosts($("timeline"), r.ok ? r.data : [],
    state.feed === "following" ? "You are not following anyone yet. Pick someone under People to follow." : "No posts yet. Be the first!");
}

async function showExplore() {
  resetPage("Explore", false);
  $("search-page").hidden = false;
  const box = $("timeline");

  const live = $("search-input").value.trim();
  if (live) {                                  // something is typed: keep showing its results
    const res = await fetchSearch(live);
    if (res) paintSearch(box, res);
    return;
  }

  setTabs(EXPLORE_TABS, state.etab, (k) => { state.etab = k; route(); });

  if (state.etab === "trending") {
    const r = await api("/api/posts/trending?limit=10");
    const list = r.ok ? r.data : [];
    if (!list.length) { box.replaceChildren(el("p", "empty", "No hashtags yet. Try posting #hello")); return; }
    box.replaceChildren(...list.map((t, i) => {
      const a = el("a", "trend-row");
      a.href = "#/search/" + encodeURIComponent(t.tag);
      a.append(el("span", "handle", (i + 1) + " · Trending"), el("strong", "", t.tag),
               el("span", "handle", t.count + (t.count === 1 ? " post" : " posts")));
      return a;
    }));
    return;
  }

  if (state.etab === "foryou") {
    const r = await api("/api/posts?feed=popular");
    const posts = r.ok ? r.data : [];
    if (!posts.length) { box.replaceChildren(el("p", "empty", "Nothing popular yet.")); return; }
    const star = posts.find((p) => p.mediaType === "image") || posts[0];
    box.replaceChildren(renderHero(star), ...posts.filter((p) => p !== star).map((p) => renderPost(p)));
    return;
  }

  const q = "#" + state.etab;
  const r = await api("/api/posts?feed=search&q=" + encodeURIComponent(q));
  renderPosts(box, r.ok ? r.data : [], "No posts with " + q + " yet. Post something with " + q);
}

async function showSearch(q) {
  resetPage("Explore", true);
  $("search-page").hidden = false;
  $("search-input").value = q;
  const box = $("timeline");
  if (!q.trim()) { box.replaceChildren(el("p", "empty", "Search for people or posts. Try a #hashtag.")); return; }
  const res = await fetchSearch(q);
  if (res) paintSearch(box, res);
}

async function showPost(id) {
  resetPage("Post", true);
  const r = await api("/api/posts/" + encodeURIComponent(id));
  const box = $("timeline");
  if (!r.ok) { box.replaceChildren(el("p", "empty", "This post does not exist.")); return; }
  setCompose(true, id);
  const rr = await api("/api/posts/" + encodeURIComponent(id) + "/replies");
  const replies = rr.ok ? rr.data : [];
  box.replaceChildren(renderPost(r.data, true));
  if (replies.length) box.append(...replies.map((p) => renderPost(p)));
  else box.appendChild(el("p", "empty", "No replies yet."));
}

async function showProfile(username) {
  resetPage("@" + username, true);
  const r = await api("/api/users/" + encodeURIComponent(username));
  if (!r.ok) { $("timeline").replaceChildren(el("p", "empty", "This account does not exist.")); return; }
  const u = r.data;
  const head = $("profile-head");
  head.hidden = false;
  head.replaceChildren();

  const banner = el("div", "banner");
  if (u.coverVer) {
    const bi = el("img", "banner-img");
    bi.src = "/api/users/" + encodeURIComponent(u.username) + "/image/cover?v=" + u.coverVer;
    bi.alt = "Cover";
    banner.appendChild(bi);
  } else {
    const h = hue(u.username);
    banner.style.background = "linear-gradient(135deg, hsl(" + h + ",55%,32%), hsl(" + ((h + 50) % 360) + ",55%,16%))";
  }

  const body = el("div", "pbody");
  const top = el("div", "profile-top");
  top.appendChild(avatar(u.username, "xl"));
  const btns = el("div", "btns");
  if (state.me.id === u.id) {
    const b = el("button", "follow-btn following", "Edit profile");
    b.onclick = () => openEdit(u);
    btns.appendChild(b);
  } else {
    const m = el("a", "round-btn");
    m.href = "#/messages/" + encodeURIComponent(u.username);
    m.title = "Message";
    m.innerHTML = ICONS.mail;                              // constant SVG only
    const f = el("button", "follow-btn" + (u.followingByMe ? " following" : ""), u.followingByMe ? "Following" : "Follow");
    f.onclick = async () => { await api("/api/users/" + u.id + "/follow", "POST"); route(); };
    btns.append(m, f);
  }
  top.appendChild(btns);

  body.append(top, el("h2", "pname", u.name), el("div", "handle", "@" + u.username));
  if (u.bio) body.appendChild(el("p", "bio", u.bio));
  body.appendChild(el("div", "handle",
    "Joined " + new Date(u.joined).toLocaleDateString(undefined, { month: "long", year: "numeric" })));
  body.appendChild(el("div", "stats", u.following + " Following · " + u.followers + " Followers · " + u.posts + " Posts"));
  head.append(banner, body);

  setTabs([["user", "Posts"], ["replies", "Replies"], ["media", "Media"], ["likes", "Likes"]], state.ptab,
          (k) => { state.ptab = k; route(); });
  const pr = await api("/api/posts?feed=" + state.ptab + "&username=" + encodeURIComponent(username));
  renderPosts($("timeline"), pr.ok ? pr.data : [], "Nothing here yet.");
}

async function showNotifications() {
  resetPage("Notifications", false);
  setTabs([["all", "All"], ["mentions", "Replies"]], state.ntab, (k) => { state.ntab = k; route(); });
  const box = $("timeline");
  const r = await api("/api/notifications");
  let list = r.ok ? r.data : [];
  if (state.ntab === "mentions") list = list.filter((n) => n.kind === "REPLY");
  if (!list.length) {
    box.replaceChildren(el("p", "empty", state.ntab === "mentions" ? "No replies yet." : "No notifications yet."));
  } else {
    box.replaceChildren(...list.map((n) => {
      const row = el("div", "notif" + (n.seen ? "" : " unseen"));
      const ic = el("span", "notif-ic " + n.kind.toLowerCase());
      ic.innerHTML = ICONS[NOTIF_ICON[n.kind]];              // constant SVG only
      const main = el("div", "notif-main");
      const line = el("div", "notif-line");
      line.append(el("strong", "", n.actorName), " " + NOTIF_TEXT[n.kind]);
      main.append(avatar(n.actorUsername), line);
      const col = el("div", "notif-col");
      col.appendChild(main);
      if (n.snippet) col.appendChild(el("div", "handle", n.snippet));
      row.append(ic, col);
      row.onclick = () => {
        location.hash = n.postId ? "#/post/" + n.postId : "#/profile/" + encodeURIComponent(n.actorUsername);
      };
      return row;
    }));
  }
  await api("/api/notifications/read-all", "POST");
  setBadge("notif-badge", 0);
}

async function showBookmarks() {
  resetPage("Bookmarks", false);
  const r = await api("/api/posts?feed=bookmarks");
  renderPosts($("timeline"), r.ok ? r.data : [], "You have not bookmarked any posts yet.");
}

/* ---------- messages: conversations | chat | info ---------- */
async function loadConversations(list, active) {
  const r = await api("/api/messages/conversations");
  const convs = r.ok ? r.data : [];

  const newBox = el("div", "dm-new");
  const inp = el("input");
  inp.placeholder = "New message: type a username and press Enter";
  inp.onkeydown = (e) => {
    const name = inp.value.trim().replace(/^@/, "");
    if (e.key === "Enter" && name) location.hash = "#/messages/" + encodeURIComponent(name);
  };
  newBox.appendChild(inp);
  list.replaceChildren(newBox);

  if (!convs.length) list.appendChild(el("p", "empty", "No messages yet."));
  convs.forEach((c) => {
    const row = el("a", "dm-row" + (c.username === active ? " active" : ""));
    row.href = "#/messages/" + encodeURIComponent(c.username);
    const col = el("div", "dm-col");
    const top = el("div", "dm-top");
    top.append(el("strong", "", c.name), el("span", "handle", "@" + c.username), el("span", "time", timeAgo(c.lastAt)));
    col.append(top, el("div", "dm-last" + (c.unread ? " unread" : ""), (c.lastFromMe ? "You: " : "") + c.lastMessage));
    row.append(avatar(c.username), col);
    if (c.unread) row.appendChild(el("span", "dm-badge", String(c.unread)));
    list.appendChild(row);
  });
}

function renderInfo(info, u) {
  const link = el("a", "follow-btn following", "View profile");
  link.href = "#/profile/" + encodeURIComponent(u.username);
  info.replaceChildren(avatar(u.username, "xl"), el("h3", "pname", u.name), el("div", "handle", "@" + u.username));
  if (u.bio) info.appendChild(el("p", "bio", u.bio));
  info.append(
    el("div", "handle", "Joined " + new Date(u.joined).toLocaleDateString(undefined, { month: "long", year: "numeric" })),
    el("div", "stats", u.followers + " Followers · " + u.following + " Following"),
    link
  );
}

async function openChat(chat, list, info, username) {
  const ur = await api("/api/users/" + encodeURIComponent(username));
  if (!ur.ok) { chat.replaceChildren(el("p", "empty", "This account does not exist.")); return; }
  const u = ur.data;
  if (u.id === state.me.id) { chat.replaceChildren(el("p", "empty", "You can't message yourself.")); return; }

  renderInfo(info, u);

  const head = el("div", "dm-head");
  const link = el("a", "name", u.name);
  link.href = "#/profile/" + encodeURIComponent(u.username);
  head.append(avatar(u.username), link, el("span", "handle", "@" + u.username));

  const msgs = el("div", "dm-msgs");
  const form = el("div", "dm-form");
  const input = el("input");
  input.placeholder = "Write a message";
  input.maxLength = 1000;
  const send = el("button", "post-btn", "Send");
  form.append(input, send);
  chat.replaceChildren(head, msgs, form);

  const load = async () => {
    const r = await api("/api/messages/with/" + encodeURIComponent(username));
    if (!r.ok) return;
    const stick = !msgs.children.length || msgs.scrollHeight - msgs.scrollTop - msgs.clientHeight < 80;
    msgs.replaceChildren(...r.data.map((m) => {
      const b = el("div", "bubble " + (m.mine ? "mine" : "theirs"));
      b.append(el("div", "", m.content), el("span", "time", timeAgo(m.createdAt)));
      return b;
    }));
    if (stick) msgs.scrollTop = msgs.scrollHeight;
  };

  const doSend = async () => {
    const text = input.value.trim();
    if (!text) return;
    const r = await api("/api/messages/to/" + encodeURIComponent(username), "POST", { content: text });
    if (r.ok) {
      input.value = "";
      await load();
      msgs.scrollTop = msgs.scrollHeight;
      loadConversations(list, username);
    } else {
      alert(errText(r));
    }
  };
  send.onclick = doSend;
  input.onkeydown = (e) => { if (e.key === "Enter") doSend(); };

  await load();
  refreshBadge();
  state.timer = setInterval(load, 4000);
  input.focus();
}

async function showMessages(username) {
  resetPage("Messages", false);
  document.body.classList.add("wide");
  const list = el("div", "dm-list");
  const chat = el("div", "dm-chat");
  const info = el("div", "dm-info");
  const wrap = el("div", "dm" + (username ? "" : " no-info"));
  wrap.append(list, chat, info);
  $("timeline").replaceChildren(wrap);

  await loadConversations(list, username);
  if (username) await openChat(chat, list, info, username);
  else chat.appendChild(el("p", "empty", "Select a conversation or start a new one."));
}

/* ---------- right column ---------- */
async function loadSuggestions() {
  const r = await api("/api/users/suggestions");
  const box = $("suggestions");
  const list = r.ok ? r.data : [];
  if (!list.length) { box.replaceChildren(el("p", "handle", "No suggestions right now.")); return; }
  box.replaceChildren(...list.map(userRow));
}

async function loadTrending() {
  const r = await api("/api/posts/trending");
  const box = $("trending");
  const list = r.ok ? r.data : [];
  if (!list.length) { box.replaceChildren(el("p", "handle", "No hashtags yet. Try posting #hello")); return; }
  box.replaceChildren(...list.map((t) => {
    const a = el("a", "trend");
    a.href = "#/search/" + encodeURIComponent(t.tag);
    a.append(el("strong", "", t.tag), el("span", "handle", t.count + (t.count === 1 ? " post" : " posts")));
    return a;
  }));
}

$("copy-link").onclick = async () => {
  const btn = $("copy-link");
  try { await navigator.clipboard.writeText(location.origin); btn.textContent = "Copied!"; }
  catch (e) { btn.textContent = location.origin; }
  setTimeout(() => { btn.textContent = "Copy link"; }, 2500);
};

/* ---------- routing ---------- */
async function loadAvatars() {
  const r = await api("/api/users/avatars");
  state.avatars = r.ok && r.data && typeof r.data === "object" ? r.data : {};
}

async function route() {
  clearInterval(state.timer);
  document.body.classList.remove("wide");
  await loadAvatars();

  const h = location.hash || "#/home";
  const m = h.match(/^#\/([^\/]*)\/?(.*)$/) || [];
  const page = m[1] || "home";
  let arg = m[2] || "";
  try { arg = decodeURIComponent(arg); } catch (e) {}

  let key = page === "search" ? "explore" : page;
  if (page === "profile" && arg !== state.me.username) key = "";
  document.querySelectorAll(".nav-item").forEach((a) => a.classList.toggle("active", a.dataset.page === key));

  if (page === "profile") await showProfile(arg);
  else if (page === "post") await showPost(arg);
  else if (page === "notifications") await showNotifications();
  else if (page === "messages") await showMessages(arg);
  else if (page === "bookmarks") await showBookmarks();
  else if (page === "explore") await showExplore();
  else if (page === "search") await showSearch(arg);
  else await showHome();

  refreshBadge();
  loadSuggestions();
  loadTrending();
}
window.onhashchange = () => {
  state.ptab = "user";
  state.etab = "foryou";
  state.ntab = "all";
  $("search-input").value = "";
  window.scrollTo(0, 0);
  route();
};

async function loadMe() {
  const r = await api("/api/auth/me");
  if (!r.ok) { location.href = "/login.html"; return false; }
  await loadAvatars();
  state.me = r.data;
  const me = state.me;
  $("nav-profile").href = "#/profile/" + encodeURIComponent(me.username);
  $("pill-avatar").replaceChildren(avatar(me.username));
  $("pill-name").textContent = me.name;
  $("pill-handle").textContent = "@" + me.username;
  $("compose-avatar").replaceChildren(avatar(me.username));
  return true;
}

/* ---------- edit profile (name, bio, photo, cover) ---------- */
function coverPreview() {
  const box = $("edit-cover");
  box.replaceChildren();
  const u = state.editUser;
  if (u.coverVer) {
    const i = el("img", "banner-img");
    i.src = "/api/users/" + encodeURIComponent(u.username) + "/image/cover?v=" + u.coverVer;
    i.alt = "Cover";
    box.appendChild(i);
  }
}

function avatarPreview() {
  $("edit-avatar").replaceChildren(avatar(state.editUser.username, "lg"));
}

function openEdit(u) {
  state.editUser = { username: u.username, coverVer: u.coverVer };
  $("edit-name").value = u.displayName || "";
  $("edit-bio").value = u.bio || "";
  $("edit-msg").textContent = "";
  coverPreview();
  avatarPreview();
  $("edit-dialog").showModal();
}

async function afterImageChange(kind, ver) {
  if (kind === "cover") state.editUser.coverVer = ver;
  await loadMe();                              // reloads photos, sidebar and composer picture
  coverPreview();
  avatarPreview();
}

async function uploadImage(kind, file) {
  if (!file) return;
  const fd = new FormData();
  fd.append("file", file);
  const r = await api("/api/users/me/image/" + kind, "POST", fd);
  if (!r.ok) { $("edit-msg").textContent = errText(r); return; }
  $("edit-msg").textContent = "";
  await afterImageChange(kind, r.data.version);
}

async function removeImage(kind) {
  const r = await api("/api/users/me/image/" + kind, "DELETE");
  if (!r.ok) { $("edit-msg").textContent = errText(r); return; }
  $("edit-msg").textContent = "";
  await afterImageChange(kind, null);
}

$("cover-input").onchange = async () => { await uploadImage("cover", $("cover-input").files[0]); $("cover-input").value = ""; };
$("avatar-input").onchange = async () => { await uploadImage("avatar", $("avatar-input").files[0]); $("avatar-input").value = ""; };
$("cover-remove").onclick = () => removeImage("cover");
$("avatar-remove").onclick = () => removeImage("avatar");

$("edit-cancel").onclick = () => $("edit-dialog").close();
$("edit-dialog").onclose = () => route();      // refresh the page behind the window
$("edit-save").onclick = async () => {
  const r = await api("/api/users/me", "PUT", { displayName: $("edit-name").value, bio: $("edit-bio").value });
  if (r.ok) { await loadMe(); $("edit-dialog").close(); }
  else $("edit-msg").textContent = errText(r);
};

/* ---------- compose (text + photo or video) ---------- */
function clearMedia() {
  state.media = null;
  $("media-input").value = "";
  $("img-preview").hidden = true;
  $("vid-preview").hidden = true;
  $("vid-preview").removeAttribute("src");
  $("media-clear").hidden = true;
}

function clearCompose() {
  $("content").value = "";
  $("counter").textContent = "0 / 280";
  $("post-msg").textContent = "";
  clearMedia();
}

$("media-input").onchange = () => {
  const f = $("media-input").files[0];
  if (!f) return;
  const isVideo = f.type.startsWith("video/");
  const max = isVideo ? 30 * 1024 * 1024 : 5 * 1024 * 1024;
  if (f.size > max) {
    $("post-msg").textContent = isVideo ? "Video must be 30 MB or smaller" : "Image must be 5 MB or smaller";
    $("media-input").value = "";
    return;
  }
  $("post-msg").textContent = "";
  state.media = f;
  const url = URL.createObjectURL(f);
  $("img-preview").hidden = isVideo;
  $("vid-preview").hidden = !isVideo;
  if (isVideo) $("vid-preview").src = url; else $("img-preview").src = url;
  $("media-clear").hidden = false;
};
$("media-clear").onclick = clearMedia;

$("content").oninput = () => {
  $("counter").textContent = $("content").value.length + " / 280";
};

$("post-btn").onclick = async () => {
  const fd = new FormData();
  fd.append("content", $("content").value);
  if (state.replyTo) fd.append("parentId", state.replyTo);
  if (state.media) fd.append("image", state.media);
  $("post-btn").disabled = true;
  const r = await api("/api/posts", "POST", fd);
  $("post-btn").disabled = false;
  if (r.ok) { clearCompose(); route(); }
  else $("post-msg").textContent = errText(r);
};

$("side-post").onclick = () => {
  location.hash = "#/home";
  window.scrollTo(0, 0);
  setTimeout(() => $("content").focus(), 300);
};

/* ---------- logout, back ---------- */
$("logout-btn").onclick = async () => {
  await api("/api/auth/logout", "POST");
  location.href = "/login.html";
};

$("back-btn").onclick = () => {
  if (history.length > 1) history.back(); else location.hash = "#/home";
};

/* ---------- live search boxes ---------- */
// Explore box: results show in the page while you type
$("search-input").oninput = debounce(async () => {
  const q = $("search-input").value.trim();
  if (!q) {
    searchSeq++;
    if (location.hash.startsWith("#/search")) location.hash = "#/explore"; else route();
    return;
  }
  $("tabs").hidden = true;
  const res = await fetchSearch(q);
  if (res) paintSearch($("timeline"), res);
}, 250);
$("search-input").onkeydown = (e) => {
  const q = $("search-input").value.trim();
  if (e.key === "Enter" && q) location.hash = "#/search/" + encodeURIComponent(q);
};

// Right-column box: a small result list drops down while you type
function ddRow(href) {
  const a = el("a", "dd-row");
  a.href = href;
  return a;
}

$("side-search").oninput = debounce(async () => {
  const q = $("side-search").value.trim();
  const box = $("side-results");
  if (!q) { searchSeq++; box.hidden = true; box.replaceChildren(); return; }
  const res = await fetchSearch(q);
  if (!res) return;

  box.replaceChildren();
  res.users.slice(0, 5).forEach((u) => {
    const a = ddRow("#/profile/" + encodeURIComponent(u.username));
    const who = el("div", "who");
    who.append(el("strong", "", u.name), el("span", "handle", "@" + u.username));
    a.append(avatar(u.username), who);
    box.appendChild(a);
  });
  res.posts.slice(0, 5).forEach((p) => {
    const a = ddRow("#/post/" + p.id);
    const who = el("div", "who");
    const snippet = p.content.length > 60 ? p.content.slice(0, 60) + "…" : p.content;
    who.append(el("span", "snippet", snippet), el("span", "handle", "@" + p.username));
    a.append(avatar(p.username), who);
    box.appendChild(a);
  });
  if (!res.users.length && !res.posts.length) box.appendChild(el("div", "dd-empty", "No results for " + q));
  const all = ddRow("#/search/" + encodeURIComponent(q));
  all.classList.add("dd-all");
  all.textContent = "Search for " + q;
  box.appendChild(all);
  box.hidden = false;
}, 250);

$("side-search").onkeydown = (e) => {
  const q = $("side-search").value.trim();
  if (e.key === "Enter" && q) {
    location.hash = "#/search/" + encodeURIComponent(q);
    $("side-results").hidden = true;
  }
};
$("side-search").onfocus = () => { if ($("side-results").children.length) $("side-results").hidden = false; };
$("side-results").onclick = () => { $("side-results").hidden = true; $("side-search").value = ""; };
document.addEventListener("click", (e) => {
  if (!e.target.closest(".side-wrap")) $("side-results").hidden = true;
});

/* ---------- start ---------- */
(async function init() {
  if (!(await loadMe())) return;
  route();
  setInterval(refreshBadge, 10000);
})();