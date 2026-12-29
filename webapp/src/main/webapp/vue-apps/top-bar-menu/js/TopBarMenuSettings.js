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
import { CARD_WIDTH, hasSubmenuCard, normalizeCardImages, normalizeSubmenuCards } from './TopBarMenuCards.js';


// The display options of the menu, as stored in its window's preferences: a value outside an option's list is ignored
// and the option takes its default. An empty object means no option was ever set: the menu displays as it did before
// the options existed.
const OPTIONS = {
  selectedItemStyle: ['LINE', 'BACKGROUND', 'TEXT'],
  submenus: ['LIST', 'COLUMNS'],
  openSubmenusOn: ['HOVER', 'CLICK'],
  onScroll: ['SCROLLS_AWAY', 'STAYS_AT_TOP', 'FLOATS'],
  atTop: ['SOLID', 'TRANSPARENT'],
  mobile: ['MENU_BUTTON', 'SCROLLING_TABS'],
};

const SWITCHES = ['showIconsInTopBar', 'showIconsInSubmenus', 'showDescriptionsInSubmenus'];

export const DEFAULT_SETTINGS = Object.freeze({
  selectedItemStyle: 'LINE',
  selectedItemColor: null,
  submenus: 'LIST',
  // by the name of a page of the top bar, then of a group of its submenu: only the groups shown on 2 columns
  submenuColumns: Object.freeze({}),
  // by the name of a page of the top bar: the card at the end of its submenu, and the address of the card's image
  submenuCards: Object.freeze({}),
  cardImages: Object.freeze({}),
  openSubmenusOn: 'HOVER',
  showIconsInTopBar: false,
  showIconsInSubmenus: false,
  showDescriptionsInSubmenus: false,
  // null: the choice in force before the option, sticky when the site branding or the top banner section makes it so
  onScroll: null,
  atTop: 'SOLID',
  mobile: 'SCROLLING_TABS',
});

export function normalizeSubmenuColumns(stored) {
  const pages = parseObject(stored);
  return Object.fromEntries(Object.keys(pages)
    .map(page => [page, Object.fromEntries(Object.entries(parseObject(pages[page])).filter(([, columns]) => columns === 2))])
    .filter(([, groups]) => Object.keys(groups).length));
}

export function getGroupColumns(submenuColumns, pageName, groupName) {
  return ownValue(ownValue(submenuColumns, pageName), groupName) === 2 ? 2 : 1;
}

export function setGroupColumns(submenuColumns, pageName, groupName, columns) {
  return normalizeSubmenuColumns({
    ...submenuColumns,
    [pageName]: {...ownValue(submenuColumns, pageName), [groupName]: columns},
  });
}

function leadsToPage(navigation) {
  return !!navigation.pageKey || !!navigation.children?.some?.(child => leadsToPage(child));
}

export function getOpenableChildren(navigation) {
  return (navigation?.children || []).filter(child => leadsToPage(child));
}

// The columns of a page's submenu: one per entry, titled by it when it holds pages, the entry itself otherwise
export function getColumnGroups(navigation, submenuColumns) {
  return getOpenableChildren(navigation).map(group => {
    const children = getOpenableChildren(group);
    return {
      navigation: group,
      children,
      titled: !!children.length,
      columns: children.length ? getGroupColumns(submenuColumns, navigation.name, group.name) : 1,
    };
  });
}

// The width these columns take when nothing limits it, known before they are displayed: the sizes of
// .topbar-menu-columns in the application's stylesheet
export function getColumnsWidth(navigation, settings) {
  const groups = getColumnGroups(navigation, settings?.submenuColumns);
  const columns = groups.reduce((count, group) => count + group.columns, 0);
  const card = hasSubmenuCard(settings, navigation.name) ? CARD_WIDTH + 24 : 0;
  return columns * 220 + Math.max(0, groups.length - 1) * 24 + card + 32;
}

export function normalizeSettings(stored) {
  const settings = {...DEFAULT_SETTINGS, configured: false};
  if (!stored || typeof stored !== 'object') {
    return settings;
  }
  Object.keys(OPTIONS).forEach(name => {
    if (OPTIONS[name].includes(stored[name])) {
      settings[name] = stored[name];
      settings.configured = true;
    }
  });
  SWITCHES.forEach(name => {
    if (stored[name] === 'true' || stored[name] === 'false' || typeof stored[name] === 'boolean') {
      settings[name] = String(stored[name]) === 'true';
      settings.configured = true;
    }
  });
  if (COLOR_PATTERN.test(stored.selectedItemColor || '')) {
    settings.selectedItemColor = stored.selectedItemColor;
    settings.configured = true;
  }
  settings.submenuColumns = normalizeSubmenuColumns(stored.submenuColumns);
  settings.submenuCards = normalizeSubmenuCards(stored.submenuCards);
  settings.cardImages = normalizeCardImages(stored.cardImages);
  return settings;
}

// The preferences a save sends: every option, a null removing the stored value
export function toPreferences(settings) {
  const submenuColumns = normalizeSubmenuColumns(settings.submenuColumns);
  const submenuCards = normalizeSubmenuCards(settings.submenuCards);
  const preferences = [...Object.keys(OPTIONS), ...SWITCHES, 'selectedItemColor'].map(name => ({
    name,
    value: settings[name] === null || typeof settings[name] === 'undefined' ? null : String(settings[name]),
  }));
  preferences.push({
    name: 'submenuColumns',
    value: Object.keys(submenuColumns).length ? JSON.stringify(submenuColumns) : null,
  });
  preferences.push({
    name: 'submenuCards',
    value: Object.keys(submenuCards).length ? JSON.stringify(submenuCards) : null,
  });
  return preferences;
}
