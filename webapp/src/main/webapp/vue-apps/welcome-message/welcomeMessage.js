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
 * @param {object} settings settings of a device
 * @param {object} user {firstName, fullName, avatarUrl}, null for a visitor
 * @param {object} context {language, defaultLanguage, translate}
 * @returns {string} the line to show, empty for none
 */
export function getGreeting(settings, user, {language, defaultLanguage, translate}) {
  let text = '';
  if (settings.showText) {
    text = settings.text === 'custom'
      ? settings.customText?.[language] || settings.customText?.[defaultLanguage]
      : translate(`welcomeMessage.text.${settings.text}`);
  }
  return [text, settings.showFirstName && user?.firstName].filter(Boolean).join(' ');
}

/**
 * @param {object} settings settings of a device
 * @param {object} user {firstName, fullName, avatarUrl}, null for a visitor
 * @returns {boolean} whether the avatar shows
 */
export function hasAvatar(settings, user) {
  return !!(settings.showAvatar && user?.avatarUrl);
}
