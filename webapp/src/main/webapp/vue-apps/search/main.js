import './initComponents.js';

// get overrided components if exists
if (extensionRegistry) {
  const overrideComponents = extensionRegistry.loadComponents('SearchApplication');
  if (overrideComponents && overrideComponents.length) {
    overrideComponents.forEach(cmp => {
      Vue.component(cmp.componentName, cmp.componentOptions);
    });
  }
}

const appId = 'SearchApplication';
const appName = 'Search';

let initialized = false;

// Handle Tag Link click
document.onclick = (event) => {
  if (event?.target?.className
      && JSON.stringify(event.target.className).includes('metadata-tag')) {
    const tagName = event.target.innerText;
    if (tagName
      && document.querySelector(`#${appId}`)) {
      event.stopPropagation();
      event.preventDefault();
      if (!initialized) {
        init(tagName.replace('#', ''));
      }
      document.dispatchEvent(new CustomEvent('search-metadata-tag', {detail: tagName.replace('#', '')}));
    }
  }
};

/**
 * Opens the search drawer on a search asked by another application of the page
 *
 * @param {object} request {term, types, spaceIds}, no type or no space for all
 * @param {Array} connectors search connectors, for a page without the search button
 * @returns {Promise<void>} resolved once the drawer was asked to open
 */
export async function openSearch(request, connectors) {
  if (initialized) {
    document.dispatchEvent(new CustomEvent('search-request', {detail: request}));
  } else if (document.querySelector(`#${appId}`)) {
    await init(null, request);
  } else {
    await importSkins(['social/Search', ...connectors.map(connector => connector.cssModule)]);
    if (document.querySelector(`#${appId}`)) {
      return openSearch(request, connectors);
    }
    const parent = document.createElement('div');
    parent.id = appId;
    document.querySelector('#vuetify-apps').appendChild(parent);
    await init(null, request, JSON.parse(JSON.stringify(connectors)));
  }
}

export async function init(tagName, request, hostedConnectors) {
  if (initialized || !document.querySelector(`#${appId}`)) {
    return;
  }
  initialized = true;
  const connectors = hostedConnectors || JSON.parse(document.getElementById('searchConnectorsDefaultValue').value);
  const skinUrls = hostedConnectors ? [] : JSON.parse(document.getElementById('searchSkinUrlsDefaultValue').value);
  await new Promise(resolve => Vue.createApp({
    data: {
      disableAutoSearch: false,
      disablePlaceholder: false,
      tagName,
      request,
      buttonHidden: !!hostedConnectors,
      connectors,
      skinUrls,
    },
    computed: {
      isMobile() {
        return this.$vuetify.breakpoint.smAndDown;
      }
    },
    created() {
      document.addEventListener('search-disable-auto-search', this.setDisableAutoSearch);
      document.addEventListener('search-disable-no-result', this.setDisablePlaceholder);
      resolve();
    },
    methods: {
      setDisableAutoSearch() {
        this.disableAutoSearch = true;
      },
      setDisablePlaceholder() {
        this.disablePlaceholder = true;
      },
    },
    template: `<search-application id="${appId}" :connectors="connectors" :skin-urls="skinUrls" />`,
    vuetify: Vue.prototype.vuetifyOptions,
    i18n: exoi18n.i18n,
  }, `#${appId}`, appName));
  Vue.prototype.$utils.includeExtensions('SearchExtension');
}

// A style that can't be loaded doesn't keep the search from opening
function importSkins(modules) {
  return Promise.allSettled(modules
    .filter(module => module?.includes('/'))
    .map(module => Vue.prototype.$utils.importSkin(...module.split('/'))));
}
