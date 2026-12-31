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

const appId = 'spacePendingDrawer';

const lang = eXo?.env?.portal?.language || 'en';
const url = `/social/i18n/locale.portlet.social.SpacesListApplication?lang=${lang}`;

let app = null;

/**
 * Opens over the page, whichever it is, the panel of the Spaces page where the
 * user accepts or refuses the people asking to join the spaces they manage.
 *
 * @returns {Promise<void>} resolved once the panel is asked to open, rejected
 *   when it can't be shown
 */
export async function openSpacePendingRequests() {
  if (!app) {
    app = initApp().catch(e => {
      // the next click tries again
      app = null;
      throw e;
    });
  }
  (await app).$emit('space-list-pending-open');
}

/**
 * @returns {Promise<Vue>} the application holding the panel, added to the page
 */
async function initApp() {
  const i18n = await exoi18n.loadLanguageAsync(lang, url);
  const el = document.createElement('div');
  el.id = appId;
  document.querySelector('#vuetify-apps').append(el);
  return Vue.createApp({
    template: '<spaces-pending-drawer />',
    vuetify: Vue.prototype.vuetifyOptions,
    i18n,
  }, el, 'Space Pending Drawer');
}
