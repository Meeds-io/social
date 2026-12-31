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

let emojiBankPromise = null;

/**
 * The emoji list, requested when first needed: concurrent callers share one
 * request, and after a failure the next call requests it again. Its address
 * carries the assets version, as the file is kept in the browser cache.
 *
 * @returns {Promise<object>} the emoji list
 */
export function getEmojiBank() {
  if (!emojiBankPromise) {
    emojiBankPromise = fetch(`/social/json/emojiBank.json?v=${eXo.env.client.assetsVersion}`)
      .then(response => {
        if (!response.ok) {
          throw new Error(`The emoji list could not be loaded: ${response.status}`);
        }
        return response.json();
      })
      .catch(error => {
        emojiBankPromise = null;
        throw error;
      });
  }
  return emojiBankPromise;
}
