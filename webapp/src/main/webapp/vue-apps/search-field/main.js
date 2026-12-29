/*
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2026 Meeds Association contact@meeds.io
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 */
import './initComponents.js';
import {getFilters, getFiltersPlaceholder, getFiltersTitle} from './searchField.js';

// get overrided components if exists
if (extensionRegistry) {
  const components = extensionRegistry.loadComponents('SearchField');
  if (components && components.length > 0) {
    components.forEach(cmp => {
      Vue.component(cmp.componentName, cmp.componentOptions);
    });
  }
}

const lang = eXo?.env?.portal?.language || 'en';

// Portlets carries the labels of the shared components: space picker, translation
const urls = [
  `/social/i18n/locale.portlet.SearchField?lang=${lang}`,
  `/social/i18n/locale.portlet.Portlets?lang=${lang}`,
];

/**
 * @param {string} appId id of the element to mount the application in
 * @param {object} options {name, settings, spaces, limitedToSpaces, otherSpaces,
 *          connectors, canEdit, allowHiding, hidden, saveSettingsUrl, settingsUrl}, as the portlet's page gives them
 * @returns {void}
 */
export function init(appId, options) {
  const selectedTypes = options.connectors.filter(({name}) => options.settings.contentTypes.includes(name));
  exoi18n.loadLanguageAsync(lang, [...urls, ...getLabelUrls(selectedTypes)])
    .then(i18n => Vue.createApp({
      data: {
        ...options,
        language: lang,
        defaultLanguage: eXo?.env?.portal?.defaultLanguage || 'en',
      },
      methods: {
        // Only the settings name every type: the page doesn't load their labels
        loadTypeLabels() {
          return exoi18n.loadLanguageAsync(lang, getLabelUrls(this.connectors));
        },
        getPlaceholder(settings, spaces, limited) {
          return settings.placeholder?.[this.language]
            || settings.placeholder?.[this.defaultLanguage]
            || getFiltersPlaceholder(getFilters(settings, spaces, this.connectors, limited), {
              language: this.language,
              translate: (key, params) => this.$t(key, params),
              hasTranslation: key => this.$te(key),
            });
        },
        getFiltersTitle(settings, spaces, limited) {
          return settings.showFilterIcon
            && getFiltersTitle(getFilters(settings, spaces, this.connectors, limited), (key, params) => this.$t(key, params))
            || null;
        },
      },
      template: `<search-field-app id="${appId}" />`,
      i18n,
      vuetify: Vue.prototype.vuetifyOptions,
    }, `#${appId}`, 'Search Field'));
}

function getLabelUrls(connectors) {
  const bundles = new Set(connectors.map(({i18nBundle}) => i18nBundle).filter(Boolean));
  return [...bundles].map(bundle => `${eXo.env.portal.context}/${eXo.env.portal.rest}/i18n/bundle/${bundle}-${lang}.json`);
}
