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
const DATE_FORMAT = {
  weekday: 'long',
  month: 'long',
  day: 'numeric',
};

/**
 * @param {object} settings settings of a device
 * @param {object} user {firstName, fullName, avatarUrl}, null for a visitor
 * @param {object} context {today, language, defaultLanguage, translate,
 *          formatDate}
 * @returns {object} {date, greeting, subtitle}, the lines to show from top to
 *          bottom, each empty for none
 */
export function getLines(settings, user, context) {
  return {
    date: settings.showDate ? getDate(context) : '',
    greeting: getGreeting(settings, user, context),
    subtitle: settings.showSubtitle
      ? getTranslation(settings.subtitle, context) || context.translate('welcomeMessage.subtitle.default')
      : '',
  };
}

/**
 * @param {object} lines lines as {@link getLines} answers them
 * @returns {boolean} whether one of them shows
 */
export function hasLines({date, greeting, subtitle}) {
  return !!(date || greeting || subtitle);
}

function getDate({today, language, formatDate}) {
  const date = formatDate(today, DATE_FORMAT, language);
  // Some languages write the days in lower case, even on their own line
  return `${date.charAt(0).toLocaleUpperCase(language)}${date.substring(1)}`;
}

function getGreeting(settings, user, context) {
  let text = '';
  if (settings.showText) {
    text = settings.text === 'custom'
      ? getTranslation(settings.customText, context)
      : context.translate(`welcomeMessage.text.${settings.text}`);
  }
  return [text, settings.showFirstName && user?.firstName].filter(Boolean).join(' ');
}

function getTranslation(translations, {language, defaultLanguage}) {
  return translations?.[language] || translations?.[defaultLanguage];
}

/**
 * @param {object} settings settings of a device
 * @param {object} user {firstName, fullName, avatarUrl}, null for a visitor
 * @returns {boolean} whether the avatar shows
 */
export function hasAvatar(settings, user) {
  return !!(settings.showAvatar && user?.avatarUrl);
}
