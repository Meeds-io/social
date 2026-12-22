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
import {getLines} from './welcomeMessage.js';

// get overrided components if exists
if (extensionRegistry) {
  const components = extensionRegistry.loadComponents('WelcomeMessage');
  if (components && components.length > 0) {
    components.forEach(cmp => {
      Vue.component(cmp.componentName, cmp.componentOptions);
    });
  }
}

const lang = eXo?.env?.portal?.language || 'en';

// Portlets carries the labels of the shared components: hiding, translation
const urls = [
  `/social/i18n/locale.portlet.WelcomeMessage?lang=${lang}`,
  `/social/i18n/locale.portlet.Portlets?lang=${lang}`,
];

/**
 * @param {string} appId id of the element to mount the application in
 * @param {object} options {name, settings, user, canEdit, allowHiding, hidden,
 *          saveSettingsUrl, settingsUrl}, as the portlet's page gives them
 * @returns {void}
 */
export function init(appId, options) {
  exoi18n.loadLanguageAsync(lang, urls)
    .then(i18n => Vue.createApp({
      data: {
        ...options,
        language: lang,
        defaultLanguage: eXo?.env?.portal?.defaultLanguage || 'en',
        today: new Date(),
      },
      created() {
        document.addEventListener('visibilitychange', this.refreshToday);
      },
      beforeDestroy() {
        document.removeEventListener('visibilitychange', this.refreshToday);
      },
      methods: {
        // A page left open shows the date of the day the user comes back
        refreshToday() {
          if (!document.hidden) {
            this.today = new Date();
          }
        },
        getLines(settings) {
          return getLines(settings, this.user, {
            today: this.today,
            language: this.language,
            defaultLanguage: this.defaultLanguage,
            translate: key => this.$t(key),
            formatDate: this.$dateUtil.formatDateObjectToDisplay,
          });
        },
      },
      template: `<welcome-message-app id="${appId}" />`,
      i18n,
      vuetify: Vue.prototype.vuetifyOptions,
    }, `#${appId}`, 'Welcome Message'));
}
