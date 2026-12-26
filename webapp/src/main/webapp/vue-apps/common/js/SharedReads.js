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

// Reads that a page asks several times while it is built. The readers of a key share one request while it runs,
// and its answer for the seconds given (0: only while it runs). A failed read is not kept. The first reader gets
// the answer itself and each other reader its own copy, so that what one changes is not seen by another.
// Each bundle that imports this file has its own reads.
const reads = new Map();

// a request still unanswered after this time is not shared with new readers
const UNANSWERED_MILLISECONDS = 10000;

export const USER_READS = 'user/';
export const SPACE_READS = 'space/';

export function share(key, seconds, read) {
  const shared = reads.get(key);
  if (shared && shared.until > Date.now()) {
    return shared.answer.then(() => copy(shared.value));
  }
  // an entry past its time is not given again: a page left open does not hold every answer
  reads.forEach((other, otherKey) => {
    if (other.until <= Date.now()) {
      reads.delete(otherKey);
    }
  });
  const entry = {until: Date.now() + UNANSWERED_MILLISECONDS};
  entry.answer = read().then(value => {
    // copied before the first reader gets it
    entry.value = copy(value);
    entry.until = Date.now() + seconds * 1000;
    if (!seconds) {
      drop(key, entry);
    }
    return value;
  }, error => {
    drop(key, entry);
    throw error;
  });
  reads.set(key, entry);
  return entry.answer;
}

// The next reader of a key starting with the prefix sends its own request, a read in flight included
export function forget(prefix) {
  Array.from(reads.keys())
    .filter(key => key.startsWith(prefix))
    .forEach(key => reads.delete(key));
}

// Sends a write. The reads of the prefixes are forgotten when it is sent and when it is answered: a read sent in
// between may hold what was there before it
export function forgetAround(write, ...prefixes) {
  const forgetAll = () => prefixes.forEach(forget);
  forgetAll();
  return write().finally(forgetAll);
}

function drop(key, entry) {
  if (reads.get(key) === entry) {
    reads.delete(key);
  }
}

function copy(value) {
  return value && JSON.parse(JSON.stringify(value));
}
