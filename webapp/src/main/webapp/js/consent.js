/*
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2026 Meeds Association contact@meeds.io
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 */
/**
 * The visitor's choice on the cookie categories of a site, loaded in the head
 * of the pages of a site that has consent rules only.
 *
 * The rules, in eXo.env.portal.siteConsent: {hash, months, categories: [{id,
 * necessary, items: []}]}. An item is a JavaScript file or an embedded content,
 * known by its key; one that no category covers is always loaded.
 *
 * A covered script is in the page as an inert
 * <script type="text/plain" data-consent-category="…" data-src="…">, replaced
 * by a working one once its category is accepted.
 */
(function() {
  const rules = parse(window.eXo?.env?.portal?.siteConsent);
  if (!rules?.categories) {
    return;
  }

  const CHANGE_EVENT = 'site-consent-changed';
  const OPEN_SETTINGS_EVENT = 'site-consent-open-settings';
  const SETTINGS_HASH = '#cookie-settings';
  const INERT_SCRIPTS = 'script[type="text/plain"][data-consent-category]';
  const STORAGE_KEY = `site-consent-${window.eXo.env.portal.siteId}`;

  let choice = readChoice();
  let settingsRequested = window.location.hash === SETTINGS_HASH;

  function parse(value) {
    try {
      return value && JSON.parse(value) || null;
    } catch (e) {
      return null;
    }
  }

  function readChoice() {
    try {
      const stored = parse(window.localStorage.getItem(STORAGE_KEY));
      return isValid(stored) ? stored : null;
    } catch (e) {
      // The browser refuses its storage: the visitor is asked again
      return null;
    }
  }

  // A choice is asked again after the site's delay, or once its rules changed
  function isValid(stored) {
    if (!Array.isArray(stored?.accepted) || stored.hash !== rules.hash) {
      return false;
    }
    const expiration = new Date(stored.date);
    const day = expiration.getDate();
    expiration.setMonth(expiration.getMonth() + rules.months);
    if (expiration.getDate() !== day) {
      // A month without this day: its last one, not the first ones of the next month
      expiration.setDate(0);
    }
    return expiration.getTime() > Date.now();
  }

  /**
   * @param {String} categoryId the id of a category
   * @returns {Boolean} true when what the category covers may be loaded
   */
  function isAccepted(categoryId) {
    const category = rules.categories.find(c => c.id === categoryId);
    return !!category && (!!category.necessary || !!choice?.accepted.includes(categoryId));
  }

  /**
   * @param {String} item the key of a script or of an embedded content
   * @returns {String} the id of the category that covers it, null without one
   */
  function getItemCategory(item) {
    return rules.categories.find(c => c.items?.includes(item))?.id || null;
  }

  /**
   * @param {String} item the key of a script or of an embedded content
   * @returns {Boolean} true when it may be loaded
   */
  function isItemAccepted(item) {
    const categoryId = getItemCategory(item);
    return !categoryId || isAccepted(categoryId);
  }

  /**
   * Keeps the visitor's choice and applies it. What was loaded can't be
   * unloaded: the page is loaded again when a category accepted so far is
   * refused.
   *
   * @param {Array<String>} categoryIds the ids of the accepted categories
   * @returns {void}
   */
  function save(categoryIds) {
    const accepted = rules.categories
      .filter(category => !category.necessary && categoryIds.includes(category.id))
      .map(category => category.id);
    const isRefusing = !!choice?.accepted.some(id => !accepted.includes(id));
    choice = {date: Date.now(), hash: rules.hash, accepted};
    let isStored = true;
    try {
      window.localStorage.setItem(STORAGE_KEY, JSON.stringify(choice));
    } catch (e) {
      // The choice then lasts the page, which would forget it if loaded again
      isStored = false;
    }
    if (isRefusing && isStored) {
      window.location.reload();
    } else {
      activateScripts();
      document.dispatchEvent(new CustomEvent(CHANGE_EVENT));
    }
  }

  /**
   * Accepts one more category, as the button of a blocked content does
   *
   * @param {String} categoryId the id of the category
   * @returns {void}
   */
  function accept(categoryId) {
    save([...(choice?.accepted || []), categoryId]);
  }

  function activateScripts() {
    document.querySelectorAll(INERT_SCRIPTS).forEach(inert => {
      if (isAccepted(inert.dataset.consentCategory)) {
        const script = document.createElement('script');
        // In the order of the page, as the scripts it replaces
        script.async = false;
        script.src = inert.dataset.src;
        inert.replaceWith(script);
      }
    });
  }

  function openSettings() {
    settingsRequested = true;
    document.dispatchEvent(new CustomEvent(OPEN_SETTINGS_EVENT));
  }

  /**
   * @returns {Boolean} true, once, when the settings were asked for: the
   *          application showing them may be displayed after the request
   */
  function takeSettingsRequest() {
    const isRequested = settingsRequested;
    settingsRequested = false;
    return isRequested;
  }

  // A link that already is the page's address changes no hash
  document.addEventListener('click', event => {
    const link = event.target?.closest?.('a[href]');
    if (link?.hash === SETTINGS_HASH
        && link.origin === window.location.origin
        && link.pathname === window.location.pathname) {
      event.preventDefault();
      openSettings();
    }
  });
  window.addEventListener('hashchange', () => {
    if (window.location.hash === SETTINGS_HASH) {
      openSettings();
    }
  });

  // The scripts accepted on an earlier visit load as the page is read
  activateScripts();
  if (document.readyState === 'loading') {
    const observer = new MutationObserver(activateScripts);
    observer.observe(document.documentElement, {childList: true, subtree: true});
    document.addEventListener('DOMContentLoaded', () => {
      observer.disconnect();
      activateScripts();
    });
  }

  window.eXo.consent = {
    CHANGE_EVENT,
    OPEN_SETTINGS_EVENT,
    hasChoice: () => !!choice,
    isAccepted,
    isItemAccepted,
    getItemCategory,
    save,
    accept,
    openSettings,
    takeSettingsRequest,
  };
})();
