<template>
  <pinneable-drawer
    id="searchDialog"
    v-model="drawer"
    :loading="loading"
    app-name="search"
    expanded
    right>
    <template #title>
      {{ $t("Search.page.title") }}
    </template>
    <template v-if="drawer" #content>
      <v-card
        :key="contentKey"
        :class="!$root.isMobile && 'pa-4' || ''"
        class="d-flex flex-column page-background"
        min-height="100%"
        flat>
        <v-card
          :class="!$root.isMobile && 'singlePageApplication card-border-radius' || ''"
          class="pa-0 flex-grow-1 d-flex flex-column fill-height overflow-hidden layout-drawer"
          flat>
          <search-toolbar
            ref="toolbar"
            v-model="term"
            :standalone="standalone" />
          <search-results
            ref="results"
            :connectors="connectors"
            :term="term"
            :ignore-current-space="!!replacedFilters"
            @loading="loading = $event"
            @favorites-changed="favorites = $event"
            @tags-changed="selectedTags = $event"
            @filter-changed="changeURI" />
        </v-card>
      </v-card>
    </template>
  </pinneable-drawer>
</template>
<script>
// The page URL and title the search URL replaces, shared by every search
// drawer of the page (the top bar's, an App Center quick action's, one stuck
// to a side): the first to open saves them, the last to close restores them
const replacedPage = {
  uri: null,
  title: null,
  openDrawers: 0,
};

export default {
  props: {
    connectors: {
      type: Array,
      default: () => [],
    },
    skinUrls: {
      type: Array,
      default: () => [],
    },
    // Search to open the drawer with: {term, types, spaceIds}
    request: {
      type: Object,
      default: null,
    },
  },
  data: () => ({
    drawer: false,
    loading: false,
    term: null,
    favorites: false,
    selectedTags: [],
    selectedSpaces: [],
    standalone: false,
    // The user's own search, given back when the one another application asked for is closed
    replacedFilters: null,
    contentKey: 0,
    companyName: eXo?.env?.portal?.companyName
  }),
  computed: {
    buttonTooltip() {
      return this.$t('Search.button.tooltip.open', {0: 'Ctrl + Alt + F'});
    },
    searchUri() {
      return `${eXo.env.portal.context}/${eXo.env.portal.portalName}/search`;
    },
  },
  watch: {
    standalone: {
      immediate: true,
      handler() {
        if (this.standalone) {
          this.drawer = this.standalone;
        }
      },
    },
    term() {
      this.changeURI();
      if (!this.loading && this.drawer) {
        this.setWindowTitle();
      }
    },
    favorites() {
      this.changeURI();
    },
    selectedTags() {
      this.changeURI();
    },
    selectedSpaces() {
      this.changeURI();
    },
    loading() {
      if (!this.loading) {
        this.$root.$applicationLoaded();
      }
    },
    drawer() {
      if (this.drawer) {
        if (!replacedPage.openDrawers && window.location.pathname.indexOf(this.searchUri) !== 0) {
          replacedPage.uri = window.location.href;
          replacedPage.title = window.document.title;
        }
        replacedPage.openDrawers++;
        this.$root.$emit('search-opened');
        document.dispatchEvent(new CustomEvent('search-opened'));
        this.changeURI();
        this.setWindowTitle();
      } else {
        this.$root.$emit('search-closed');
        document.dispatchEvent(new CustomEvent('search-closed'));
        this.releasePage();
        if (this.replacedFilters) {
          this.applyFilters(this.replacedFilters);
          this.replacedFilters = null;
        }
      }
    },
  },
  created() {
    if (this.skinUrls && this.skinUrls.length) {
      this.skinUrls.forEach(skinUrl => {
        if (!document.querySelector(`link[href="${skinUrl}"]`)) {
          const link = document.createElement('link');
          link.type = 'text/css';
          link.rel = 'stylesheet';
          link.href = skinUrl;
          document.head.appendChild(link);
        }
      });
    }

    const lang = eXo.env.portal.language;
    const basePath = `${eXo.env.portal.context}/${eXo.env.portal.rest}`;
    const urls = [`/social/i18n/locale.portlet.Portlets?lang=${lang}`];
    if (this.connectors && this.connectors.length) {
      this.connectors.forEach(connector => {
        if (connector.i18nBundle) {
          urls.push(`${basePath}/i18n/bundle/${connector.i18nBundle}-${lang}.json`);
        }
      });
    }
    this.loading = true;
    exoi18n.loadLanguageAsync(lang, urls)
      .then(() => this.$nextTick())
      .finally(() => {
        this.loading = false;
        this.setWindowTitle();
      });

    this.standalone = window.location.pathname.indexOf(this.searchUri) === 0;
    if (this.standalone) {
      const search = window.location.search && window.location.search.substring(1);
      if (search) {
        const parameters = new URLSearchParams(search);
        const selectedTypes = window.decodeURIComponent(parameters?.get('types'));
        if (selectedTypes && selectedTypes.trim().length) {
          this.connectors.forEach(connector => {
            connector.enabled = selectedTypes.includes(connector.name);
          });
        }
        this.term = parameters?.get('q') || '';
        this.favorites = parameters?.get('favorites') === 'true';
        this.selectedTags = parameters?.get('tags')?.split(',') || [];
        this.selectedSpaces = parameters.getAll('spaceId') || [];
      }
    }
    this.$root.$on('spaces-changed', this.setSelectedSpaces);
    document.addEventListener('search-open', this.open);
    document.addEventListener('search-metadata-tag', this.open);
  },
  mounted() {
    if (this.request) {
      this.openRequest(this.request);
    } else {
      this.drawer = true;
    }
  },
  beforeDestroy() {
    if (this.drawer) {
      this.releasePage();
    }
    this.$root.$off('spaces-changed', this.setSelectedSpaces);
    document.removeEventListener('search-open', this.open);
    document.removeEventListener('search-metadata-tag', this.open);
  },
  methods: {
    releasePage() {
      replacedPage.openDrawers = Math.max(replacedPage.openDrawers - 1, 0);
      if (!replacedPage.openDrawers && replacedPage.uri) {
        window.history.replaceState('', replacedPage.title, replacedPage.uri);
        window.document.title = replacedPage.title || `${this.$t('search.window.title')} - ${this.companyName}`;
        replacedPage.uri = null;
        replacedPage.title = null;
      }
    },
    toogle() {
      this.drawer = !this.drawer;
    },
    open(event) {
      if (event) {
        event.preventDefault();
        event.stopPropagation();
      }
      this.drawer = true;
    },
    async openRequest({term, types, spaceIds}) {
      this.replacedFilters = this.replacedFilters || {
        term: this.term,
        types: this.connectors.filter(connector => connector.enabled).map(connector => connector.name),
        spaceIds: this.selectedSpaces,
        favorites: this.favorites,
        tags: this.selectedTags,
      };
      this.applyFilters({term, types, spaceIds, favorites: false, tags: []});
      if (this.drawer) {
        // The content reads its filters in the URL when created
        this.changeURI();
        this.contentKey++;
      } else {
        // The opening saves the page's URL, which the watchers of the filters would change first
        await this.$nextTick();
        this.drawer = true;
      }
    },
    applyFilters({term, types, spaceIds, favorites, tags}) {
      const all = !this.connectors.some(connector => types.includes(connector.name));
      this.connectors.forEach(connector => connector.enabled = all || types.includes(connector.name));
      this.term = term;
      this.selectedSpaces = spaceIds;
      this.favorites = favorites;
      this.selectedTags = tags;
    },
    changeURI() {
      if (!this.drawer) {
        return;
      }
      const term = window.encodeURIComponent(this.term || '');
      const enabledConnectorNames = this.connectors.filter(connector => connector.enabled).map(connector => connector.name);
      let enabledConnectorsParam = '';
      if (enabledConnectorNames.length !== this.connectors.length) {
        enabledConnectorsParam = window.encodeURIComponent(enabledConnectorNames.join(','));
      }
      let pageUri = `${this.searchUri}?q=${term}&types=${enabledConnectorsParam}`;
      if (this.favorites) {
        pageUri += '&favorites=true';
      }
      if (this.selectedTags && this.selectedTags.length) {
        pageUri += `&tags=${this.selectedTags.join(',')}`;
      }
      if (this.selectedSpaces && this.selectedSpaces.length) {
        this.selectedSpaces.forEach(id => {
          pageUri += `&spaceId=${id}`;
        });
      }
      window.history.replaceState('', this.$t('Search.page.title'), pageUri);
    },
    setWindowTitle() {
      const termTitle = this.term ? `${this.term} - ` : '';
      const searchWindowTitle = `${termTitle}${this.$t('search.window.title')} - ${this.companyName}`;
      window.document.title = searchWindowTitle;
    },
    setSelectedSpaces(selectedSpaces) {
      this.selectedSpaces = selectedSpaces || [];
    }
  },
};
</script>
