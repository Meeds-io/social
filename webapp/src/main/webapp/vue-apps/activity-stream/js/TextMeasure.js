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

// The texts of the stream are measured in one way: in an animation frame, all those to measure together. A measure
// reads the page and sets data, nothing else, so all of them read before Vue renders a button, for the one layout the
// frame computes anyway. A text is measured when it is followed, when the observer sees its box change and when the
// window is resized. The observer sees the box, not what a clamp hides: a font or an image that comes after a text
// fills its lines changes nothing it sees, and the next resize measures that text.
const measures = new Map();
const asked = new Set();
let frame = null;

function measureAsked() {
  frame = null;
  // each in its own microtask: one that throws stops none of the others, and they all read before Vue renders what
  // they set, its render being queued after them
  asked.forEach(element => window.queueMicrotask(measures.get(element)));
  asked.clear();
}

function ask(element) {
  // the observer may report an element that is no longer followed
  if (measures.has(element)) {
    asked.add(element);
    frame = frame || window.requestAnimationFrame(measureAsked);
  }
}

// it only asks for the measures: a render inside this callback would resize an ancestor that another observer watches,
// as the stream does, and the browser would report that resize as an undelivered notification
const observer = window.ResizeObserver
  ? new window.ResizeObserver(entries => entries.forEach(entry => ask(entry.target)))
  : null;

window.addEventListener('resize', () => measures.forEach((measure, element) => ask(element)));

// follows element instead of previous, an element a render replaced, and returns the followed one: previous when
// there is no element
export function followText(element, measure, previous) {
  if (!element || element === previous) {
    return previous;
  }
  unfollowText(previous);
  measures.set(element, measure);
  observer?.observe(element);
  ask(element);
  return element;
}

export function unfollowText(element) {
  if (measures.delete(element)) {
    asked.delete(element);
    observer?.unobserve(element);
  }
}
