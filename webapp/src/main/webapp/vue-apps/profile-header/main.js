import './initComponents.js';

// get overrided components if exists
if (extensionRegistry) {
  const components = extensionRegistry.loadComponents('ProfileHeader');
  if (components && components.length > 0) {
    components.forEach(cmp => {
      Vue.component(cmp.componentName, cmp.componentOptions);
    });
  }
}

document.dispatchEvent(new CustomEvent('displayTopBarLoading'));

//getting language of user
const lang = eXo && eXo.env.portal.language || 'en';

//should expose the locale ressources as REST API 
const urls = [
  `/social/i18n/locale.portlet.social.ProfileHeader?lang=${lang}`,
  `/social/i18n/locale.portlet.Portlets?lang=${lang}`,
  `/social/i18n/locale.portlet.social.PeopleListApplication?lang=${lang}`
];

const appId = 'ProfileHeader';
const cacheId = `${appId}_${eXo.env.portal.profileOwnerIdentityId}`;

export function init(settings) {
  exoi18n.loadLanguageAsync(lang, urls).then(i18n => {
    const appElement = document.createElement('div');
    appElement.id = appId;

    Vue.createApp({
      data() {
        return {
          settings
        };
      },
      mounted() {
        document.dispatchEvent(new CustomEvent('hideTopBarLoading'));
      },
      template: `<profile-header 
                   v-cacheable="{cacheId: '${cacheId}'}" 
                   id="${appId}" 
                   max-upload-size="${settings.maxUploadSize}" />`,
      i18n,
      vuetify: Vue.prototype.vuetifyOptions,
    }, appElement, 'Profile Header');
  });
}
