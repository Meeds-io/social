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
/**
 * @param {string} settingsUrl resource URL of the portlet
 * @returns {Promise<object>} the stored settings, as the portlet answers them
 */
export function getSettings(settingsUrl) {
  return fetch(settingsUrl.replaceAll('&amp;', '&'), {
    method: 'GET',
    credentials: 'include',
  }).then(resp => {
    if (!resp?.ok) {
      throw new Error('Error while retrieving the settings of the application');
    }
    return resp.json();
  });
}

/**
 * Resolves even when the portlet refused the settings, which the portal
 * answers with a 200: read them again to know.
 *
 * @param {string} saveSettingsUrl action URL of the portlet
 * @param {object} settings settings to store
 * @param {object} params other parameters the portlet reads
 * @returns {Promise<void>} resolved once the request completed
 */
export function saveSettings(saveSettingsUrl, settings, params) {
  return fetch(saveSettingsUrl.replaceAll('&amp;', '&'), {
    method: 'POST',
    credentials: 'include',
    headers: {
      'Content-Type': 'application/x-www-form-urlencoded',
    },
    body: new URLSearchParams({...params, settings: JSON.stringify(settings)}).toString(),
  }).then(resp => {
    if (!resp?.ok) {
      throw new Error('Error while saving the settings of the application');
    }
  });
}

/**
 * @param {object} settings settings as sent
 * @param {object} stored settings as read again
 * @returns {boolean} whether both are the same, whatever the order of the keys
 *          and without the empty translations, which are not stored
 */
export function isSameSettings(settings, stored) {
  return serialize(settings) === serialize(stored);
}

function serialize(value) {
  if (!value || typeof value !== 'object') {
    return JSON.stringify(value);
  }
  return Object.keys(value)
    .filter(key => value[key] !== null && !(typeof value[key] === 'string' && !value[key].trim()))
    .sort((a, b) => a.localeCompare(b))
    .map(key => `${key}:{${serialize(value[key])}}`)
    .join(',');
}
