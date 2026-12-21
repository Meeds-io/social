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


// The display options of the menu, as stored in its window's preferences: a value outside an option's list is ignored
// and the option takes its default. An empty object means no option was ever set: the menu displays as it did before
// the options existed.
const OPTIONS = {
  selectedItemStyle: ['LINE', 'BACKGROUND', 'TEXT'],
  submenus: ['LIST'],
  openSubmenusOn: ['HOVER', 'CLICK'],
  alignment: ['LEFT', 'CENTER', 'RIGHT'],
  onScroll: ['SCROLLS_AWAY', 'STAYS_AT_TOP', 'FLOATS'],
  atTop: ['SOLID', 'TRANSPARENT'],
  mobile: ['MENU_BUTTON', 'SCROLLING_TABS'],
};

const SWITCHES = ['showIconsInTopBar', 'showIconsInSubmenus', 'showDescriptionsInSubmenus'];

export const COLOR_PATTERN = /^#([0-9a-fA-F]{3,4}|[0-9a-fA-F]{6}|[0-9a-fA-F]{8})$/;

export const DEFAULT_SETTINGS = Object.freeze({
  selectedItemStyle: 'LINE',
  selectedItemColor: null,
  submenus: 'LIST',
  openSubmenusOn: 'HOVER',
  alignment: 'CENTER',
  showIconsInTopBar: false,
  showIconsInSubmenus: false,
  showDescriptionsInSubmenus: false,
  // null: the choice in force before the option, sticky when the site branding or the top banner section makes it so
  onScroll: null,
  atTop: 'SOLID',
  mobile: 'SCROLLING_TABS',
});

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
  return settings;
}

// The preferences a save sends: every option, a null removing the stored value
export function toPreferences(settings) {
  return [...Object.keys(OPTIONS), ...SWITCHES, 'selectedItemColor'].map(name => ({
    name,
    value: settings[name] === null || typeof settings[name] === 'undefined' ? null : String(settings[name]),
  }));
}
