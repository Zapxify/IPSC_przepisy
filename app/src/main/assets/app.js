(() => {
  const DISCIPLINES = ['pistolet-pl', 'karabin-pl', 'strzelba-pl'];
  const BOOKMARKS_KEY = 'ipsc_offline_bookmarks_v1';

  const state = {
    activeTab: 'pistolet-pl',
    query: '',
    datasets: {},
    bookmarks: loadBookmarks(),
  };

  const rulesContainer = document.getElementById('rulesContainer');
  const appendixContainer = document.getElementById('appendixContainer');
  const statusBanner = document.getElementById('statusBanner');
  const searchInput = document.getElementById('searchInput');
  const clearSearchBtn = document.getElementById('clearSearchBtn');
  const tabButtons = Array.from(document.querySelectorAll('.tab'));

  function loadBookmarks() {
    try {
      return new Set(JSON.parse(localStorage.getItem(BOOKMARKS_KEY) || '[]'));
    } catch (_) {
      return new Set();
    }
  }

  function saveBookmarks() {
    try {
      localStorage.setItem(BOOKMARKS_KEY, JSON.stringify(Array.from(state.bookmarks)));
    } catch (_) {
      // Ignore storage errors if quota exceeded.
    }
  }

  async function loadAllDatasets() {
    try {
      const entries = await Promise.all(
        DISCIPLINES.map(async (id) => {
          const response = await fetch(`dane/${id}.json`, { cache: 'no-store' });
          if (!response.ok) {
            throw new Error(`HTTP ${response.status} dla dane/${id}.json`);
          }
          const json = await response.json();
          return [id, json];
        })
      );
      entries.forEach(([id, data]) => {
        state.datasets[id] = data;
      });
      handleHashChange();
    } catch (err) {
      statusBanner.hidden = false;
      statusBanner.textContent = `Błąd ładowania lokalnych plików JSON: ${err.message}`;
    }
  }

  function setActiveTab(tabId) {
    state.activeTab = tabId;
    tabButtons.forEach((btn) => {
      btn.classList.toggle('active', btn.dataset.tab === tabId);
    });

    const isAppendix = tabId === 'zalaczniki';
    rulesContainer.hidden = isAppendix;
    appendixContainer.hidden = !isAppendix;

    if (!isAppendix) {
      renderRules();
    }
  }

  function renderRules() {
    const dataset = state.datasets[state.activeTab];
    if (!dataset) {
      rulesContainer.innerHTML = '<div class="empty-state">Wczytywanie lokalnych danych...</div>';
      return;
    }

    const q = state.query.trim().toLowerCase();
    const sections = dataset.sections.filter((section) => {
      if (!q) return true;
      const hay = [
        section.number,
        section.title,
        section.summary,
        ...(section.points || []).map((p) => `${p.code} ${p.text}`),
      ]
        .join(' ')
        .toLowerCase();
      return hay.includes(q);
    });

    if (sections.length === 0) {
      rulesContainer.innerHTML = `<div class="empty-state">Brak wyników dla frazy „${escapeHtml(state.query)}”.</div>`;
      return;
    }

    const currentHash = window.location.hash.replace(/^#/, '');

    rulesContainer.innerHTML = sections
      .map((section) => {
        const isHighlighted = currentHash === section.id;
        const isSaved = state.bookmarks.has(section.id);
        const badgeClass = section.severity === 'dq' ? 'rule-num dq' : 'rule-num';
        const pointsHtml = (section.points || [])
          .map(
            (p) =>
              `<li><strong>${escapeHtml(p.code)}</strong>${escapeHtml(p.text)}</li>`
          )
          .join('');

        return `
          <article class="card ${isHighlighted ? 'highlighted' : ''}" id="${escapeHtml(section.id)}">
            <div class="card-head">
              <div class="card-head-left">
                <a class="${badgeClass}" href="#${escapeHtml(section.id)}">§ ${escapeHtml(section.number)}</a>
                <h2>${escapeHtml(section.title)}</h2>
              </div>
              <button
                class="bookmark-btn ${isSaved ? 'saved' : ''}"
                type="button"
                data-bookmark="${escapeHtml(section.id)}"
              >${isSaved ? '★ Zapisano' : '☆ Zakładka'}</button>
            </div>
            <p>${escapeHtml(section.summary)}</p>
            <ul class="subrules">${pointsHtml}</ul>
          </article>
        `;
      })
      .join('');
  }

  function handleHashChange() {
    const rawHash = window.location.hash.replace(/^#/, '');
    document.querySelectorAll('.card.highlighted').forEach((el) => el.classList.remove('highlighted'));

    if (!rawHash) {
      setActiveTab(state.activeTab);
      window.scrollTo({ top: 0, behavior: 'smooth' });
      return;
    }

    if (rawHash.startsWith('zal-')) {
      setActiveTab('zalaczniki');
    } else {
      const matchedDiscipline = DISCIPLINES.find((d) => rawHash.startsWith(d));
      if (matchedDiscipline) {
        setActiveTab(matchedDiscipline);
      } else {
        setActiveTab(state.activeTab);
      }
    }

    requestAnimationFrame(() => {
      const target = document.getElementById(rawHash);
      if (target) {
        target.classList.add('highlighted');
        target.scrollIntoView({ behavior: 'smooth', block: 'start' });
      }
    });
  }

  function escapeHtml(str) {
    return String(str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');
  }

  tabButtons.forEach((btn) => {
    btn.addEventListener('click', () => {
      const tabId = btn.dataset.tab;
      if (window.location.hash) {
        window.location.hash = tabId === 'zalaczniki' ? '#zal-tarcze' : `#${tabId}`;
      }
      setActiveTab(tabId);
    });
  });

  searchInput.addEventListener('input', (e) => {
    state.query = e.target.value;
    clearSearchBtn.hidden = state.query.length === 0;
    if (state.activeTab === 'zalaczniki') {
      setActiveTab('pistolet-pl');
    } else {
      renderRules();
    }
  });

  clearSearchBtn.addEventListener('click', () => {
    searchInput.value = '';
    state.query = '';
    clearSearchBtn.hidden = true;
    renderRules();
    searchInput.focus();
  });

  rulesContainer.addEventListener('click', (e) => {
    const btn = e.target.closest('[data-bookmark]');
    if (!btn) return;
    const id = btn.getAttribute('data-bookmark');
    if (state.bookmarks.has(id)) {
      state.bookmarks.delete(id);
    } else {
      state.bookmarks.add(id);
    }
    saveBookmarks();
    renderRules();
  });

  window.addEventListener('hashchange', handleHashChange);

  loadAllDatasets();
})();
