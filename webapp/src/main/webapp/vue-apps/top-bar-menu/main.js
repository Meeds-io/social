/*
  This file is part of the Meeds project (https://meeds.io/).
  Copyright (C) 2022 Meeds Association contact@meeds.io
  This program is free software; you can redistribute it and/or
  modify it under the terms of the GNU Lesser General Public
  License as published by the Free Software Foundation; either
  version 3 of the License, or (at your option) any later version.
  This program is distributed in the hope that it will be useful,
  but WITHOUT ANY WARRANTY; without even the implied warranty of
  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
  Lesser General Public License for more details.
  You should have received a copy of the GNU Lesser General Public License
  along with this program; if not, write to the Free Software Foundation,
  Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
*/

import './initComponents.js';

// get overridden components if exists
if (extensionRegistry) {
  const components = extensionRegistry.loadComponents('TopBarNavigationMenu');
  if (components && components.length > 0) {
    components.forEach(cmp => {
      Vue.component(cmp.componentName, cmp.componentOptions);
    });
  }
}

//getting language of user
const lang = eXo && eXo.env.portal.language || 'en';

const url = `/social/i18n/locale.portlet.Portlets?lang=${lang}`;

const vuetify = Vue.prototype.vuetifyOptions;

const appId = 'topBarMenu';

import { normalizeSettings } from './js/TopBarMenuSettings.js';

export function init(cacheId, parentNodeId, pageLanguage, settings, editContext) {
  document.dispatchEvent(new CustomEvent('displayTopBarLoading'));

  const appElement = document.createElement('div');
  appElement.id = appId;
  // the texts of the settings are loaded for the editors only: the menu is on every page
  const urls = editContext?.canEdit ? [url, `/social/i18n/locale.portlet.TopBarMenuSettings?lang=${lang}`] : url;
  exoi18n.loadLanguageAsync(lang, urls).then(i18n =>
    // init Vue app when locale resources are ready
    Vue.createApp({
      data: {
        cacheId,
        parentNodeId,
        pageLanguage,
        isTopBarElement: true,
        settings: normalizeSettings(settings),
        canEdit: !!editContext?.canEdit && !!editContext?.portletStorageId,
        portletStorageId: editContext?.portletStorageId || null,
        siteKeyType: editContext?.siteType || null,
        siteKeyName: editContext?.siteName || null,
        editedSite: editContext?.editedSite || null,
      },
      template: `<top-bar-navigation-menu v-cacheable id="${appId}" />`,
      vuetify,
      i18n
    }, appElement, 'TopBar Navigation Menu')
  ).finally(() => document.dispatchEvent(new CustomEvent('hideTopBarLoading')));
}