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

// How an application draws its items (links, shortcuts, cards, buttons…) from a look its settings hold: the skin's
// look-* and hover-* classes draw it, this module gives their classes and colors. A look has:
//   layout      CARDS, ROW (a line of items) or COLUMN (lines, whose icon alone is drawn over the style)
//   style       NONE, FILLED, TINT or OUTLINE
//   border      a light ring around a filled card
//   radius      the corners of a card in pixels, one value or four joined by '-', top left first then clockwise
//   ownColors   whether each item takes its own color, color being the one of an item without any
//   color       #RRGGBB or #RRGGBBAA, empty for the icon color of the branding
//   showIcon, iconSize, showName, showDescription, namePosition (INSIDE or BELOW a card)
//   hoverEffect NONE, LIFT, POP or SHINE, in CARDS and ROW
//   hAlign, vAlign (START, CENTER or END), listInRow
//   defaultColor the color of an item without any, the icon color where the list is (see getSkinIconColor)
//   backgroundColor what a translucent fill shows over, where the list is (see getSkinBackgroundColor)
//   mobile      whether a list of cards is drawn smaller, on a page narrower than MOBILE_WIDTH (see toMobileLook)

import {contrastRatio, isHexColor, opaqueColor} from '../../styling-inputs/js/ColorContrast.js';

export const LAYOUTS = ['CARDS', 'COLUMN', 'ROW'];

export const STYLES = ['NONE', 'FILLED', 'TINT', 'OUTLINE'];

export const HOVER_EFFECTS = ['NONE', 'LIFT', 'POP', 'SHINE'];

export const ICON_SIZES = {S: 20, M: 26, L: 32};

export const MIN_ICON_SIZE = 12;

export const MAX_ICON_SIZE = 80;

export const CORNERS = {SQUARE: '0', ROUNDED: '8', CIRCLE: '120'};

export const MAX_RADIUS = 120;

// Where the sm-and-down display classes apply, as the Welcome Message's mobile settings do: the preset's smAndDown is a phone only
export const MOBILE_WIDTH = 960;

// Dark enough for a white icon to contrast with each at 4.5:1
export const SUGGESTED_COLORS = {
  purple: '#7257FF',
  orange: '#CE4811',
  pink: '#D82980',
  teal: '#278276',
  blue: '#2376CA',
  ochre: '#9D6B0A',
  red: '#D43D3D',
  gray: '#68768A',
};

// The suggested colors as color-picker's swatches: four columns of two
export const SUGGESTED_SWATCHES = [0, 2, 4, 6].map(index => Object.values(SUGGESTED_COLORS).slice(index, index + 2));

const NEW_LOOK = {
  border: true,
  radius: CORNERS.ROUNDED,
  ownColors: true,
  listInRow: true,
  hAlign: 'CENTER',
  vAlign: 'CENTER',
};

// What picking a layout always sets
const LAYOUT_LOOKS = {
  CARDS: {showIcon: true, iconSize: ICON_SIZES.M, showName: true, showDescription: false, namePosition: 'BELOW', hoverEffect: 'SHINE'},
  ROW: {showIcon: true, iconSize: ICON_SIZES.S, showName: true, showDescription: false, namePosition: 'BELOW', hoverEffect: 'NONE'},
  COLUMN: {showIcon: true, iconSize: ICON_SIZES.L, showName: true, showDescription: false, namePosition: 'BELOW', hoverEffect: 'NONE'},
};

const LAYOUT_STYLES = {CARDS: 'FILLED', ROW: 'NONE', COLUMN: 'NONE'};

// The room around the icon of a card, and around the one of a line
const CARD_ICON_SPACING = 38;
const MOBILE_CARD_ICON_SPACING = 24;
const MOBILE_MIN_ICON_SIZE = 16;
const MOBILE_ICON_SIZES = {[ICON_SIZES.L]: ICON_SIZES.M, [ICON_SIZES.M]: ICON_SIZES.S, [ICON_SIZES.S]: ICON_SIZES.S};
const TILE_ICON_SPACING = 14;

const WHITE = '#FFFFFF';
const BLACK = '#000000';
const MIN_ICON_CONTRAST = 3;

// Read once per display mode: a switch between light and dark renders without a reload, and reading the observable
// version makes the looks computed from these colors compute again
const displayMode = window.Vue?.observable ? window.Vue.observable({version: 0}) : {version: 0};
const colors = {version: -1};
document.addEventListener('displayModeChanged', () => displayMode.version++);

function getColors() {
  if (colors.version !== displayMode.version) {
    Object.assign(colors, {version: displayMode.version, brandingIconColor: null, icons: new WeakMap(), backgrounds: new WeakMap()});
  }
  return colors;
}

/**
 * @param {string} layout a layout
 * @returns {object} the look a new list of this layout starts with
 */
export function getNewLook(layout) {
  return {...NEW_LOOK, ...LAYOUT_LOOKS[layout], layout, style: LAYOUT_STYLES[layout], color: null};
}

/**
 * The look a list takes when a layout is picked: the layout's own icon size, names and hover effect, and the style
 * the list last had in that layout; the other values stay as they are.
 *
 * @param {object} look the current look
 * @param {string} layout the layout picked
 * @param {object} visited the looks left since the settings were opened, by layout
 * @param {object} defaults what the application's own new lists start with instead
 * @returns {object} the look of the layout
 */
export function pickLayout(look, layout, visited = {}, defaults = {}) {
  const previous = visited[layout];
  return {
    ...getNewLook(layout),
    ...defaults,
    ...look,
    ...LAYOUT_LOOKS[layout],
    layout,
    style: previous?.style || LAYOUT_STYLES[layout],
  };
}

/**
 * @param {string} radius the corners
 * @returns {Array} the four corners in pixels, top left first then clockwise
 */
export function getCorners(radius) {
  const corners = String(radius || CORNERS.SQUARE).split('-').map(Number);
  return corners.length === 4 ? corners : new Array(4).fill(corners[0]);
}

/**
 * @param {object} look a look
 * @returns {number} the size in pixels of a card, or of the tile behind the icon of a line
 */
export function getItemSize(look) {
  if (look.layout === 'COLUMN') {
    return look.iconSize + TILE_ICON_SPACING;
  }
  return look.iconSize + (look.mobile ? MOBILE_CARD_ICON_SPACING : CARD_ICON_SPACING);
}

/**
 * @param {object} look a look
 * @param {boolean} mobile whether the page is narrower than MOBILE_WIDTH (see isMobileWidth)
 * @returns {object} the look, with smaller cards on a tablet or a phone when it is a list of cards
 */
export function toMobileLook(look, mobile) {
  if (!mobile || look.layout !== 'CARDS') {
    return look;
  }
  const iconSize = MOBILE_ICON_SIZES[look.iconSize] || Math.max(MOBILE_MIN_ICON_SIZE, look.iconSize - 6);
  return {...look, iconSize, mobile: true};
}

/**
 * @param {number} width the page width, $vuetify.breakpoint.width
 * @returns {boolean} whether the page shows its mobile display
 */
export function isMobileWidth(width) {
  return width < MOBILE_WIDTH;
}

export function isCircle(look, size = getItemSize(look)) {
  return look.layout === 'CARDS' && Math.min(...getCorners(look.radius)) * 2 >= size;
}

// A circle has no room for a name
export function isNameBelow(look, size) {
  return look.layout === 'CARDS' && (look.namePosition === 'BELOW' || isCircle(look, size));
}

export function isBordered(look) {
  return look.layout === 'CARDS' && look.style === 'FILLED' && !!look.border;
}

/**
 * @param {object} look a look
 * @returns {string} the class of an item that plays the look's hover effect, empty for none
 */
export function getHoverClass(look) {
  if (look.layout === 'COLUMN' || !look.hoverEffect || look.hoverEffect === 'NONE') {
    return '';
  }
  return look.hoverEffect === 'LIFT' && look.layout === 'CARDS' ? 'hover-lift-shadow' : `hover-${look.hoverEffect.toLowerCase()}`;
}

/**
 * @param {object} look a look
 * @returns {string} the padding of a list that clips its edges, over which its items move: a pill that grows widens more than its margin
 */
export function getHoverRoom(look) {
  if (!getHoverClass(look)) {
    return '';
  }
  return look.hoverEffect === 'POP' && look.layout === 'ROW' ? 'py-1 px-2' : 'py-1';
}

/**
 * @param {object} look a look
 * @param {string} ownColor the item's own color, none for an item without any
 * @returns {string} the color the item is drawn with: a list read from before the looks has #00000000, no fill
 */
export function getItemColor(look, ownColor) {
  return look.ownColors && ownColor || look.color || look.defaultColor || getBrandingIconColor();
}

/**
 * @param {object} look a look
 * @param {string} ownColor the item's own color, none for an item without any
 * @returns {boolean} whether a color shows behind the item
 */
export function isFilled(look, ownColor) {
  return (look.style === 'FILLED' || look.style === 'TINT') && !!getSolidColor(getItemColor(look, ownColor));
}

/**
 * The classes and style of what the look draws: a card, a pill, or the tile behind the icon of a line
 *
 * @param {object} look a look
 * @param {string} ownColor the item's own color, none for an item without any
 * @returns {object} its classes, as an array, and its style
 */
export function getShape(look, ownColor) {
  const color = getItemColor(look, ownColor);
  const solidColor = getSolidColor(color);
  const style = {};
  style.borderRadius = look.layout === 'COLUMN' ? `${CORNERS.ROUNDED}px` : getCorners(look.radius).map(corner => `${corner}px`).join(' ');
  const classes = [];
  if (look.style === 'FILLED' && color) {
    classes.push('look-filled');
    const [from, to] = getGradient(color, look.backgroundColor);
    style['--look-from'] = from;
    style['--look-to'] = to;
  } else if (look.style === 'TINT' && solidColor) {
    classes.push('look-tint');
    style['--look-color'] = solidColor;
  } else if (look.style === 'OUTLINE') {
    // Without a color, the skin's border color
    classes.push('look-outline');
    if (solidColor) {
      style['--look-color'] = solidColor;
    }
  } else if (look.style !== 'FILLED' || look.layout !== 'CARDS') {
    classes.push('look-none');
  }
  if (isBordered(look)) {
    classes.push(look.mobile ? 'look-ring look-ring-small' : 'look-ring');
  }
  return {classes, style};
}

/**
 * @param {object} look a look
 * @param {string} ownColor the item's own color, none for an item without any
 * @param {string} skinIconColor what getSkinIconColor returns where the item is
 * @returns {string} the color of the item's icon, null where the page's own stays
 */
export function getIconColor(look, ownColor, skinIconColor) {
  const color = getItemColor(look, ownColor);
  if (look.style !== 'FILLED') {
    return getSolidColor(color);
  }
  // A light fill keeps the skin's icon color while it shows enough
  const readableColor = getReadableColor(color, look.backgroundColor);
  return readableColor === BLACK && isHexColor(skinIconColor)
         && contrastRatio(skinIconColor, composite(color, look.backgroundColor)) >= MIN_ICON_CONTRAST ? skinIconColor : readableColor;
}

/**
 * @param {object} look a look
 * @param {string} ownColor the item's own color, none for an item without any
 * @returns {string} the color of a name written over the item's fill, null elsewhere: the page's own stays
 */
export function getNameColor(look, ownColor) {
  return look.style === 'FILLED' && look.layout !== 'COLUMN' ? getReadableColor(getItemColor(look, ownColor), look.backgroundColor) : null;
}

/**
 * @param {string} color a color
 * @returns {string} its #RRGGBB form, so that an icon is never transparent, null for none or a fully transparent one
 */
export function getSolidColor(color) {
  return parseColor(color)?.[3] ? color.substring(0, 7) : null;
}

// color-picker offers no transparency from a #RRGGBB color
export function withAlpha(color) {
  return /^#[0-9a-f]{6}$/i.test(color || '') ? `${color}FF` : color;
}

// The icon color the branding gives to applications, or the skin's default one: the same in a page and in its drawers
export function getBrandingIconColor() {
  const cache = getColors();
  cache.brandingIconColor = cache.brandingIconColor || readColor(probe => {
    probe.className = 'icon-default-color';
    probe.style.setProperty('--allPagesBaseIconColor', 'var(--allPagesAppIconColor)');
  });
  return cache.brandingIconColor;
}

// The color of the skin's icon-default-color class where an application is: its page and its own style may set it
export function getSkinIconColor(appElement) {
  const container = appElement?.parentElement || document.body;
  const icons = getColors().icons;
  if (!icons.has(container)) {
    icons.set(container, readColor(probe => probe.className = 'icon-default-color', container));
  }
  return icons.get(container);
}

// The color a translucent fill shows over: the first background behind the application, white when none is set
export function getSkinBackgroundColor(appElement) {
  const container = appElement?.parentElement || document.body;
  const backgrounds = getColors().backgrounds;
  if (!backgrounds.has(container)) {
    let element = container;
    let color = null;
    while (element && !color) {
      color = toHexColor(window.getComputedStyle(element).backgroundColor, true);
      element = element.parentElement;
    }
    backgrounds.set(container, color || WHITE);
  }
  return backgrounds.get(container);
}

// null when the computed color can't be read: the page's own color then stays
function readColor(setColor, container = document.body) {
  const probe = document.createElement('span');
  setColor(probe);
  container.appendChild(probe);
  const color = toHexColor(window.getComputedStyle(probe).color);
  probe.remove();
  return color;
}

// The #RRGGBB form of a computed rgb() or rgba() color, null for another, or for a transparent one when asked
function toHexColor(computedColor, skipTransparent) {
  const channels = /^rgba?\((\d+), (\d+), (\d+)(?:, ([\d.]+))?\)/.exec(computedColor || '');
  if (!channels || skipTransparent && typeof channels[4] === 'string' && Number(channels[4]) === 0) {
    return null;
  }
  return `#${channels.slice(1, 4).map(channel => Number(channel).toString(16).padStart(2, '0')).join('').toUpperCase()}`;
}

// White or black, whichever contrasts more with the color the fill shows over its background, null with no fill or a
// fully transparent one
function getReadableColor(fill, background) {
  const rgba = parseColor(fill);
  if (!rgba || !rgba[3]) {
    return null;
  }
  const shown = composite(fill, background);
  return contrastRatio(WHITE, shown) >= contrastRatio(BLACK, shown) ? WHITE : BLACK;
}

// The opaque color a fill shows over a background, white when it has none
function composite(fill, background) {
  const rgba = parseColor(fill);
  const under = parseColor(isHexColor(background) ? opaqueColor(background) : WHITE);
  return `#${rgba.slice(0, 3)
    .map((channel, index) => Math.round(channel * rgba[3] + under[index] * (1 - rgba[3])).toString(16).padStart(2, '0'))
    .join('')
    .toUpperCase()}`;
}

// The channels of a #RRGGBB or #RRGGBBAA color, null for another
function parseColor(color) {
  const channels = /^#([0-9a-f]{2})([0-9a-f]{2})([0-9a-f]{2})([0-9a-f]{2})?$/i.exec(color || '');
  return channels && [1, 2, 3].map(index => Number.parseInt(channels[index], 16)).concat(channels[4] ? Number.parseInt(channels[4], 16) / 255 : 1);
}

// Shaded away from the icon's color only: the icon contrasts with every part at least as much as with the color itself.
// Flat when fully transparent, the icon keeping the page's color
function getGradient(color, background) {
  const rgba = parseColor(color);
  const readableColor = getReadableColor(color, background);
  return [
    readableColor === BLACK ? mixColor(rgba, 255) : color,
    readableColor === WHITE ? mixColor(rgba, 0) : color,
  ];
}

// 20 % closer to white (255) or black (0)
function mixColor(rgba, channel) {
  return `rgba(${rgba.slice(0, 3).map(value => Math.round(value + (channel - value) * 0.2)).join(', ')}, ${rgba[3]})`;
}
