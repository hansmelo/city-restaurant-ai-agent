(() => {
  const I18N = {
    en: {
      title: "City Restaurant & Favorites AI",
      subtitle: "Spring AI + Vector DB • Google Maps Best Reviews by Zone",
      account: "Account",
      city: "City",
      zones: "Explore Zone:",
      zoneNames: { NORTH: "North Zone", SOUTH: "South Zone", EAST: "East Zone", WEST: "West Zone" },
      exploreBtn: "Search Zone",
      syncBtn: "Sync Google Maps",
      chatHeading: "Ask the Restaurant AI Agent",
      vectorBadge: "Vector DB + Google Maps",
      chatPlaceholder: "Ask for top Google Maps restaurants in North, South, East, or West...",
      sendBtn: "Ask AI",
      favHeading: "My Visits & Favorite Restaurants",
      formTitle: "Save My Restaurant Visit & Meal",
      restaurant: "Restaurant",
      zone: "Zone",
      meal: "Meal I Ate",
      address: "Location / Address",
      rating: "My Rating",
      comment: "My Review",
      saveVisitBtn: "Save Visit to My Favorites",
      savedList: "Saved Favorites",
      refresh: "Refresh",
      openMaps: "📍 Google Maps",
      logVisit: "✍️ Log My Meal",
      mealPrefix: "🍽️ Meal: ",
      deleteBtn: "Remove",
      emptyFavs: "No favorite visits saved yet. Click 'Log My Meal' on any restaurant or fill the form above!",
      telemetryTitle: "LLM Monitoring:",
      mTokens: "Tokens (In / Out / Total):",
      mRequests: "Chats (Live / Fallback):",
      mEmbeddings: "Embeddings (Calls / Tok):",
      mLatency: "Avg Latency:",
      mCost: "Est. Cost:",
      welcome: "Welcome! Pick a city zone (North, South, East, West) or ask me in English or Portuguese for the best-reviewed Google Maps restaurants—and tell me what you ate when you visit one so I can keep your favorites list!",
      syncDone: "Google Maps sync completed for ",
      prompts: [
        "Best restaurants in the East zone",
        "Top seafood or steakhouse in the South zone",
        "Best restaurants in the North zone",
        "Show my favorite restaurants"
      ]
    },
    pt: {
      title: "IA de Restaurantes & Favoritos da Cidade",
      subtitle: "Spring AI + Banco Vetorial • Melhores Avaliações do Google Maps por Zona",
      account: "Conta",
      city: "Cidade",
      zones: "Explorar Zona:",
      zoneNames: { NORTH: "Zona Norte", SOUTH: "Zona Sul", EAST: "Zona Leste", WEST: "Zona Oeste" },
      exploreBtn: "Buscar na Zona",
      syncBtn: "Sincronizar Google Maps",
      chatHeading: "Converse com o Agente IA Gastronômico",
      vectorBadge: "Banco Vetorial + Google Maps",
      chatPlaceholder: "Peça os melhores restaurantes na Zona Norte, Sul, Leste ou Oeste...",
      sendBtn: "Perguntar",
      favHeading: "Minhas Visitas & Restaurantes Favoritos",
      formTitle: "Salvar Minha Visita & Prato que Comi",
      restaurant: "Restaurante",
      zone: "Zona",
      meal: "Prato que Comi",
      address: "Localização / Endereço",
      rating: "Minha Nota",
      comment: "Minha Avaliação",
      saveVisitBtn: "Salvar nos Meus Favoritos",
      savedList: "Favoritos Salvos",
      refresh: "Atualizar",
      openMaps: "📍 Ver no Maps",
      logVisit: "✍️ Registrar Visita",
      mealPrefix: "🍽️ Prato: ",
      deleteBtn: "Remover",
      emptyFavs: "Nenhum favorito salvo ainda. Clique em 'Registrar Visita' em um restaurante ou preencha o formulário acima!",
      telemetryTitle: "Monitoramento LLM:",
      mTokens: "Tokens (Ent / Saída / Total):",
      mRequests: "Chats (Live / Local):",
      mEmbeddings: "Embeddings (Chamadas / Tok):",
      mLatency: "Latência Média:",
      mCost: "Custo Est.:",
      welcome: "Bem-vindo! Escolha uma zona da cidade (Norte, Sul, Leste, Oeste) ou peça os restaurantes mais bem avaliados no Google Maps — e registre sua avaliação com o prato que você comeu para montar sua lista de favoritos!",
      syncDone: "Sincronização com Google Maps concluída para ",
      prompts: [
        "Melhores restaurantes na Zona Leste",
        "Frutos do mar ou churrascaria na Zona Sul",
        "Melhores restaurantes na Zona Norte",
        "Quais são meus restaurantes favoritos?"
      ]
    }
  };

  let currentLang = "en";
  let selectedZone = "EAST";

  const el = (id) => document.getElementById(id);

  function authHeaders() {
    const creds = el("auth-preset").value;
    return {
      "Authorization": "Basic " + btoa(creds),
      "Accept-Language": currentLang === "pt" ? "pt-BR" : "en",
      "X-Requested-With": "XMLHttpRequest",
      "Content-Type": "application/json"
    };
  }

  function applyTranslations() {
    const t = I18N[currentLang];
    document.documentElement.lang = currentLang === "pt" ? "pt-BR" : "en";
    el("ui-title").textContent = t.title;
    el("ui-subtitle").textContent = t.subtitle;
    el("lbl-account").textContent = t.account;
    el("lbl-city").textContent = t.city;
    el("lbl-zones").textContent = t.zones;
    el("zone-north").textContent = t.zoneNames.NORTH;
    el("zone-south").textContent = t.zoneNames.SOUTH;
    el("zone-east").textContent = t.zoneNames.EAST;
    el("zone-west").textContent = t.zoneNames.WEST;
    el("opt-north").textContent = t.zoneNames.NORTH;
    el("opt-south").textContent = t.zoneNames.SOUTH;
    el("opt-east").textContent = t.zoneNames.EAST;
    el("opt-west").textContent = t.zoneNames.WEST;
    el("btn-explore-zone").textContent = t.exploreBtn;
    el("btn-sync-maps").textContent = t.syncBtn;
    el("lbl-chat-heading").textContent = t.chatHeading;
    el("lbl-vector-badge").textContent = t.vectorBadge;
    el("chat-input").placeholder = t.chatPlaceholder;
    el("btn-send").textContent = t.sendBtn;
    el("lbl-fav-heading").textContent = t.favHeading;
    el("lbl-form-title").textContent = t.formTitle;
    el("lbl-v-restaurant").textContent = t.restaurant;
    el("lbl-v-zone").textContent = t.zone;
    el("lbl-v-meal").textContent = t.meal;
    el("lbl-v-address").textContent = t.address;
    el("lbl-v-rating").textContent = t.rating;
    el("lbl-v-comment").textContent = t.comment;
    el("btn-save-visit").textContent = t.saveVisitBtn;
    el("lbl-saved-list").textContent = t.savedList;
    el("btn-refresh-favs").textContent = t.refresh;
    el("lbl-telemetry-title").textContent = t.telemetryTitle;
    el("lbl-m-tokens").textContent = t.mTokens;
    el("lbl-m-requests").textContent = t.mRequests;
    el("lbl-m-embeddings").textContent = t.mEmbeddings;
    el("lbl-m-latency").textContent = t.mLatency;
    el("lbl-m-cost").textContent = t.mCost;

    el("btn-lang-en").classList.toggle("active", currentLang === "en");
    el("btn-lang-pt").classList.toggle("active", currentLang === "pt");

    renderQuickPrompts();
    loadFavorites();
  }

  function renderQuickPrompts() {
    const container = el("quick-prompts");
    container.innerHTML = "";
    I18N[currentLang].prompts.forEach((promptText) => {
      const btn = document.createElement("button");
      btn.type = "button";
      btn.className = "prompt-chip";
      btn.textContent = promptText;
      btn.addEventListener("click", () => {
        el("chat-input").value = promptText;
        sendChatMessage(promptText);
      });
      container.appendChild(btn);
    });
  }

  function appendMessage(role, text, restaurants = []) {
    const feed = el("chat-feed");
    const wrapper = document.createElement("div");
    wrapper.className = "msg " + (role === "user" ? "msg-user" : "msg-agent");

    const textNode = document.createElement("div");
    textNode.textContent = text;
    wrapper.appendChild(textNode);

    if (restaurants && restaurants.length > 0) {
      const grid = document.createElement("div");
      grid.className = "cards-grid";
      const t = I18N[currentLang];
      restaurants.forEach((r) => {
        const card = document.createElement("div");
        card.className = "rest-card";

        const top = document.createElement("div");
        top.className = "rest-card-top";
        const h4 = document.createElement("h4");
        h4.textContent = r.name;
        const badge = document.createElement("span");
        badge.className = "rating-badge";
        badge.textContent = `${Number(r.googleRating).toFixed(1)} ★ (${r.googleReviewCount})`;
        top.append(h4, badge);

        const meta = document.createElement("div");
        meta.className = "rest-meta";
        meta.textContent = `${r.zoneLabel} • ${r.cuisine}`;

        const rev = document.createElement("div");
        rev.className = "rest-review";
        rev.textContent = `"${r.bestGoogleReview}"`;

        const addr = document.createElement("div");
        addr.className = "rest-address";
        addr.textContent = r.address;

        const actions = document.createElement("div");
        actions.className = "rest-actions";

        const link = document.createElement("a");
        link.className = "maps-link";
        link.href = r.googleMapsUrl;
        link.target = "_blank";
        link.rel = "noopener noreferrer";
        link.textContent = t.openMaps;

        const logBtn = document.createElement("button");
        logBtn.type = "button";
        logBtn.className = "btn-mini";
        logBtn.textContent = t.logVisit;
        logBtn.addEventListener("click", () => prefillVisitForm(r));

        actions.append(link, logBtn);
        card.append(top, meta, rev, addr, actions);
        grid.appendChild(card);
      });
      wrapper.appendChild(grid);
    }

    feed.appendChild(wrapper);
    feed.scrollTop = feed.scrollHeight;
  }

  function prefillVisitForm(restaurant) {
    el("v-restaurant").value = restaurant.name;
    el("v-zone").value = restaurant.zone;
    el("v-address").value = restaurant.address;
    el("v-maps-url").value = restaurant.googleMapsUrl || "";
    el("v-meal").focus();
  }

  async function sendChatMessage(messageText) {
    const city = el("city-input").value.trim() || "São Paulo";
    appendMessage("user", messageText);
    el("chat-input").value = "";

    const res = await fetch("/api/v1/agent/chat", {
      method: "POST",
      headers: authHeaders(),
      body: JSON.stringify({
        message: messageText,
        city,
        zone: null,
        language: currentLang
      })
    });

    if (!res.ok) {
      appendMessage("agent", `Error (${res.status})`);
      return;
    }
    const data = await res.json();
    appendMessage("agent", data.answer, data.recommendedRestaurants || []);
    if (data.referencedFavorites && data.referencedFavorites.length > 0) {
      loadFavorites();
    }
    loadLlmUsage();
  }

  async function searchSelectedZone() {
    const city = el("city-input").value.trim() || "São Paulo";
    const params = new URLSearchParams({
      zone: selectedZone,
      city,
      lang: currentLang,
      limit: "6"
    });
    const res = await fetch(`/api/v1/restaurants?${params.toString()}`, {
      headers: authHeaders()
    });
    if (!res.ok) return;
    const list = await res.json();
    const zoneLabel = I18N[currentLang].zoneNames[selectedZone];
    const header =
      currentLang === "pt"
        ? `Melhores restaurantes no Google Maps em ${city} (${zoneLabel}):`
        : `Top Google Maps restaurants in ${city} (${zoneLabel}):`;
    appendMessage("agent", header, list);
    loadLlmUsage();
  }

  async function syncGoogleMapsZone() {
    const city = el("city-input").value.trim() || "São Paulo";
    const res = await fetch("/api/v1/restaurants/sync", {
      method: "POST",
      headers: authHeaders(),
      body: JSON.stringify({
        city,
        zone: selectedZone,
        language: currentLang
      })
    });
    if (!res.ok) {
      let detail = `HTTP ${res.status}`;
      try {
        const err = await res.json();
        if (err && err.detail) detail = err.detail;
      } catch (_) {}
      appendMessage("agent", `Google Maps API error: ${detail}`);
      return;
    }
    const synced = await res.json();
    const zoneLabel = I18N[currentLang].zoneNames[selectedZone];
    const note =
      synced.length > 0
        ? `${I18N[currentLang].syncDone}${zoneLabel} (${synced.length}).`
        : currentLang === "pt"
          ? `GOOGLE_MAPS_API_KEY não configurada — usando catálogo vetorial local para ${zoneLabel}.`
          : `GOOGLE_MAPS_API_KEY not configured — using local Vector DB catalog for ${zoneLabel}.`;
    appendMessage("agent", note, synced);
    loadLlmUsage();
  }

  async function loadLlmUsage() {
    const res = await fetch("/api/v1/monitoring/llm-usage", {
      headers: authHeaders()
    });
    if (!res.ok) return;
    const m = await res.json();
    el("llm-status-dot").classList.toggle("live", Boolean(m.liveGeminiActive));
    el("val-llm-model").textContent = `${m.chatModel} • ${m.embeddingModel}`;
    el("val-m-tokens").textContent = `${m.promptTokens} / ${m.completionTokens} / ${m.totalTokens}`;
    el("val-m-requests").textContent = `${m.liveChatRequests} / ${m.fallbackChatRequests}`;
    el("val-m-embeddings").textContent = `${m.embeddingCalls} / ${m.embeddingTokens}`;
    el("val-m-latency").textContent = `${Number(m.averageLatencyMs).toFixed(0)} ms`;
    el("val-m-cost").textContent = `$${Number(m.estimatedCostUsd).toFixed(6)}`;
  }

  async function loadFavorites() {
    const res = await fetch(`/api/v1/favorites?favoritesOnly=true&lang=${currentLang}`, {
      headers: authHeaders()
    });
    if (!res.ok) return;
    const items = await res.json();
    el("fav-count").textContent = String(items.length);
    const listEl = el("favorites-list");
    listEl.innerHTML = "";
    const t = I18N[currentLang];

    if (items.length === 0) {
      const empty = document.createElement("div");
      empty.className = "empty-state";
      empty.textContent = t.emptyFavs;
      listEl.appendChild(empty);
      return;
    }

    items.forEach((fav) => {
      const row = document.createElement("div");
      row.className = "fav-item";

      const top = document.createElement("div");
      top.className = "fav-item-top";
      const title = document.createElement("strong");
      title.textContent = fav.restaurantName;
      const stars = document.createElement("span");
      stars.className = "rating-badge";
      stars.textContent = `${fav.personalRating} ★`;
      top.append(title, stars);

      const meal = document.createElement("div");
      meal.className = "fav-meal";
      meal.textContent = t.mealPrefix + fav.mealEaten;

      const comment = document.createElement("div");
      comment.className = "fav-comment";
      comment.textContent = fav.reviewComment;

      const footer = document.createElement("div");
      footer.className = "fav-footer";

      const locLink = document.createElement("a");
      locLink.className = "maps-link";
      locLink.href = fav.googleMapsUrl;
      locLink.target = "_blank";
      locLink.rel = "noopener noreferrer";
      locLink.textContent = `${fav.zoneLabel} • ${t.openMaps}`;

      const del = document.createElement("button");
      del.type = "button";
      del.className = "btn-delete";
      del.textContent = t.deleteBtn;
      del.addEventListener("click", async () => {
        await fetch(`/api/v1/favorites/${fav.id}`, {
          method: "DELETE",
          headers: authHeaders()
        });
        loadFavorites();
      });

      footer.append(locLink, del);
      row.append(top, meal, comment, footer);
      listEl.appendChild(row);
    });
  }

  document.querySelectorAll(".zone-pill").forEach((pill) => {
    pill.addEventListener("click", () => {
      document.querySelectorAll(".zone-pill").forEach((p) => p.classList.remove("active"));
      pill.classList.add("active");
      selectedZone = pill.dataset.zone;
      el("v-zone").value = selectedZone;
      searchSelectedZone();
    });
  });

  el("btn-lang-en").addEventListener("click", () => {
    currentLang = "en";
    applyTranslations();
  });

  el("btn-lang-pt").addEventListener("click", () => {
    currentLang = "pt";
    applyTranslations();
  });

  el("auth-preset").addEventListener("change", () => loadFavorites());
  el("btn-explore-zone").addEventListener("click", () => searchSelectedZone());
  el("btn-sync-maps").addEventListener("click", () => syncGoogleMapsZone());
  el("btn-refresh-favs").addEventListener("click", () => loadFavorites());
  el("btn-refresh-metrics").addEventListener("click", () => loadLlmUsage());

  el("chat-form").addEventListener("submit", (e) => {
    e.preventDefault();
    const msg = el("chat-input").value.trim();
    if (msg) sendChatMessage(msg);
  });

  el("visit-form").addEventListener("submit", async (e) => {
    e.preventDefault();
    const payload = {
      restaurantName: el("v-restaurant").value.trim(),
      city: el("city-input").value.trim() || "São Paulo",
      zone: el("v-zone").value,
      locationAddress: el("v-address").value.trim(),
      googleMapsUrl: el("v-maps-url").value.trim() || null,
      mealEaten: el("v-meal").value.trim(),
      personalRating: Number(el("v-rating").value),
      reviewComment: el("v-comment").value.trim(),
      favorite: true,
      language: currentLang
    };
    const res = await fetch("/api/v1/favorites", {
      method: "POST",
      headers: authHeaders(),
      body: JSON.stringify(payload)
    });
    if (res.ok) {
      el("v-restaurant").value = "";
      el("v-meal").value = "";
      el("v-address").value = "";
      el("v-maps-url").value = "";
      el("v-comment").value = "";
      loadFavorites();
    }
  });

  applyTranslations();
  appendMessage("agent", I18N[currentLang].welcome);
  searchSelectedZone();
  loadLlmUsage();
})();
