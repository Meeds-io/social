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
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA 02110-1301, USA.
 */

// The screen of each device format, as width / height in the horizontal orientation
export const DEVICE_SCREEN_RATIOS = {
  phone: 19.5 / 9,
  tablet: 4 / 3,
  laptop: 16 / 10,
  browser: 16 / 9,
};

export const DEVICE_FORMATS = Object.keys(DEVICE_SCREEN_RATIOS);

export const ORIENTATIONS = ['horizontal', 'vertical'];

export const DEFAULT_ORIENTATION = 'horizontal';

// The values the server accepts for a frame, AttachmentImagePropertiesUtils
export const MAX_FRAME_SIZE = 200;

export const DEFAULT_FRAME_COLOR = 'light';

export function isDeviceFormat(format) {
  return DEVICE_FORMATS.includes(format);
}

export function getOrientation(format, orientation) {
  return isDeviceFormat(format) && (ORIENTATIONS.includes(orientation) && orientation || DEFAULT_ORIENTATION) || null;
}

// The width / height of a device format's screen in an orientation, 0 for any other format
export function getDeviceScreenRatio(format, orientation) {
  const ratio = DEVICE_SCREEN_RATIOS[format];
  if (!ratio) {
    return 0;
  }
  return getOrientation(format, orientation) === 'vertical' ? 1 / ratio : ratio;
}

// Whether a frame stores anything to render: a background, an accent, a radius or a margin
export function hasFrameDecoration(frame) {
  return !!(frame
    && (frame.backgroundColor
      || (frame.accentColor && frame.accentPosition && frame.accentPosition !== 'none')
      || frame.radius
      || frame.marginTop
      || frame.marginRight
      || frame.marginBottom
      || frame.marginLeft));
}

// The frame as the server stores it: blank values left out, sizes as integers
export function normalizeFrame(frame) {
  if (!frame) {
    return null;
  }
  const normalized = {};
  ['frameColor', 'backgroundColor', 'accentColor', 'accentPosition'].forEach(key => {
    if (frame[key]) {
      normalized[key] = frame[key];
    }
  });
  ['radius', 'marginTop', 'marginRight', 'marginBottom', 'marginLeft'].forEach(key => {
    const size = parseInt(frame[key]);
    if (Number.isFinite(size)) {
      normalized[key] = Math.min(Math.max(size, 0), MAX_FRAME_SIZE);
    }
  });
  return Object.keys(normalized).length && normalized || null;
}
