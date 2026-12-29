/*
  This file is part of the Meeds project (https://meeds.io/).
  Copyright (C) 2026 Meeds Association contact@meeds.io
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

import { COLOR_PATTERN, ownValue, parseObject } from './PreferenceValues.js';

// The texts of a card, each kept in every language it is translated in
export const CARD_TEXTS = ['label', 'title', 'text', 'linkLabel'];

// The width of .topbar-menu-card in the columns, in the application's stylesheet
export const CARD_WIDTH = 230;

const URL_SCHEMES = new Set(['http', 'https', 'mailto', 'tel']);

// An http, https, mailto or tel address, a path of the site or an anchor, as the server accepts them. Browsers drop
// some of the invisible characters: an address that holds one is refused, its scheme not being the one read here
export function isCardUrl(url) {
  if (typeof url !== 'string' || !url || url.length > 2000 || /[\s\p{Z}\p{Cc}\p{Cf}]/u.test(url)) {
    return false;
  } else if (url.startsWith('#')) {
    return true;
  } else if (url.startsWith('/')) {
    return !/^\/[/\\]/.test(url);
  }
  const scheme = /^([a-zA-Z][a-zA-Z0-9+.-]*):./.exec(url)?.[1];
  return !!scheme && URL_SCHEMES.has(scheme.toLowerCase());
}

function normalizeTexts(stored) {
  return Object.fromEntries(Object.entries(parseObject(stored))
    .filter(([, text]) => typeof text === 'string' && text.trim()));
}

function normalizeCard(stored) {
  const fields = parseObject(stored);
  const card = {};
  ['show', 'sameTab'].filter(name => typeof fields[name] === 'boolean').forEach(name => card[name] = fields[name]);
  CARD_TEXTS.forEach(name => {
    const texts = normalizeTexts(fields[name]);
    if (Object.keys(texts).length) {
      card[name] = texts;
    }
  });
  if (isCardUrl(fields.url)) {
    card.url = fields.url;
  }
  if (COLOR_PATTERN.test(fields.color || '')) {
    card.color = fields.color;
  }
  return card;
}

export function normalizeSubmenuCards(stored) {
  const pages = parseObject(stored);
  return Object.fromEntries(Object.keys(pages)
    .map(page => [page, normalizeCard(pages[page])])
    .filter(([, card]) => Object.keys(card).length));
}

export function normalizeCardImages(stored) {
  return Object.fromEntries(Object.entries(parseObject(stored)).filter(([, image]) => typeof image === 'string' && image));
}

// The text in the language of the page, else in its parent language, the platform's default one or the first there is
function textIn(texts, language) {
  const languages = [language, language?.split?.('-')?.[0], eXo.env.portal.defaultLanguage?.replace?.('_', '-')];
  const name = languages.find(candidate => ownValue(texts, candidate));
  return name ? texts[name] : Object.values(texts || {})[0] || null;
}

// The card shown at the end of a page's submenu, its texts in the language given: null when the submenus are not in
// columns, when the card is off, or when it has nothing to show
export function getSubmenuCard(settings, pageName, language) {
  const stored = settings?.submenus === 'COLUMNS' && ownValue(settings.submenuCards, pageName) || null;
  if (!stored?.show) {
    return null;
  }
  const card = {
    image: ownValue(settings.cardImages, pageName),
    color: stored.color || null,
    sameTab: !!stored.sameTab,
  };
  CARD_TEXTS.forEach(name => card[name] = textIn(stored[name], language));
  // a link needs a text and an address
  card.url = card.linkLabel && stored.url || null;
  return card.image || card.label || card.title || card.text || card.url ? card : null;
}

export function hasSubmenuCard(settings, pageName) {
  return !!getSubmenuCard(settings, pageName);
}

function luminance(color) {
  const hex = color.length < 7 ? color.slice(1).replace(/./g, '$&$&') : color.slice(1);
  const [red, green, blue, alpha = 255] = hex.match(/../g).map(value => Number.parseInt(value, 16));
  // a transparent color shows the white of the submenu through it
  const channels = [red, green, blue].map(value => (value * alpha + 255 * (255 - alpha)) / 255 / 255)
    .map(value => (value <= 0.03928 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4)));
  return 0.2126 * channels[0] + 0.7152 * channels[1] + 0.0722 * channels[2];
}

export function isReadableOn(color, background, minContrast = 4.5) {
  const [darker, lighter] = [luminance(color), luminance(background)].sort((a, b) => a - b);
  return (lighter + 0.05) / (darker + 0.05) >= minContrast;
}
