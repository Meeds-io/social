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

// A floating bar takes the style of the page section under it: the style chosen in the section's options, which its
// element carries in data-topbar-style, is copied on the bar's section, where the skin reads it. No color is guessed
// from the page. The bar is Light, with no attribute, over a section with no style and while one of its submenus is
// open, as the submenu's panel is.
const OPEN_SUBMENU = '[aria-haspopup="menu"][aria-expanded="true"]';

/**
 * Makes a floating bar follow the sections it passes over
 *
 * @param {HTMLElement} bar the top banner section holding the menu
 * @returns {Function} stops following and gives the bar its own look back
 */
export function followSectionStyle(bar) {
  const scrollParent = bar.closest('.site-scroll-parent') || document.querySelector('.site-scroll-parent') || document;
  let frame = null;

  const update = () => {
    frame = null;
    const style = !bar.querySelector(OPEN_SUBMENU) && getStyleUnder(bar);
    if (style && style !== 'LIGHT') {
      bar.dataset.topbarStyle = style;
    } else {
      delete bar.dataset.topbarStyle;
    }
  };
  const schedule = () => {
    frame = frame || window.requestAnimationFrame(update);
  };

  const submenuObserver = new MutationObserver(schedule);
  submenuObserver.observe(bar, {
    attributes: true,
    attributeFilter: ['aria-expanded'],
    subtree: true,
  });
  scrollParent.addEventListener('scroll', schedule, {passive: true});
  window.addEventListener('resize', schedule);
  schedule();

  return () => {
    window.cancelAnimationFrame(frame);
    submenuObserver.disconnect();
    scrollParent.removeEventListener('scroll', schedule);
    window.removeEventListener('resize', schedule);
    delete bar.dataset.topbarStyle;
  };
}

// The section at the middle of the bar's height
function getStyleUnder(bar) {
  const {top, height} = bar.getBoundingClientRect();
  const middle = top + height / 2;
  return [...document.querySelectorAll('.layout-section[data-topbar-style]')].find(section => {
    const rect = section.getBoundingClientRect();
    return rect.top <= middle && rect.bottom > middle;
  })?.dataset?.topbarStyle;
}
