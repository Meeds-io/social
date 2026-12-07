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
 * Reads at most limit bytes of a file, with the viewer's own session, so
 * that the server's access rules apply unchanged. The download stops as soon
 * as the limit is reached, so a very large file is never fully transferred
 * when the server streams it.
 *
 * @param {string} url the file's download address
 * @param {number} limit the most bytes read
 * @returns {Promise<{bytes: Uint8Array, truncated: boolean}>} the bytes
 *          read, and whether the file goes on beyond them
 */
export async function readBeginningBytes(url, limit) {
  const response = await fetch(url, {credentials: 'include'});
  if (!response.ok) {
    throw new Error(`Error ${response.status} while reading the file`);
  }
  if (!response.body?.getReader) {
    const bytes = new Uint8Array(await response.arrayBuffer());
    const truncated = bytes.length > limit;
    return {bytes: truncated ? bytes.subarray(0, limit) : bytes, truncated};
  }
  const state = {chunks: [], read: 0, truncated: false};
  await readChunks(response.body.getReader(), limit, state);
  return {bytes: concatenate(state.chunks, state.read), truncated: state.truncated};
}

/**
 * Decodes the bytes read from the beginning of a file as text, with the
 * first of the given encodings that decodes them without error; the last one
 * is used leniently, invalid sequences becoming replacement characters. A
 * file cut short may end in the middle of a character: those last bytes are
 * dropped rather than shown as a replacement character. A text cut short
 * ends at its last line break, so that no line, table row or code line is
 * split.
 *
 * @param {Uint8Array} bytes the bytes read
 * @param {boolean} truncated whether the file goes on beyond those bytes
 * @param {string[]} [encodings] the encodings tried, in order, UTF-8 alone by default
 * @returns {string} the text
 */
export function decodeBeginning(bytes, truncated, encodings = ['utf-8']) {
  let text = null;
  for (let index = 0; text === null && index < encodings.length; index++) {
    text = decodeWith(bytes, truncated, encodings[index], index < encodings.length - 1);
  }
  if (truncated) {
    const lastLineBreak = text.lastIndexOf('\n');
    text = lastLineBreak > 0 ? text.substring(0, lastLineBreak + 1) : text;
  }
  return text;
}

/**
 * Decodes bytes with one encoding. In stream mode, a character left
 * incomplete at the end is kept back by the decoder: it is flushed only when
 * the file was read in full.
 *
 * @param {Uint8Array} bytes the bytes read
 * @param {boolean} truncated whether the file goes on beyond those bytes
 * @param {string} encoding the encoding's label
 * @param {boolean} fatal whether an invalid sequence fails the decoding
 * @returns {string|null} the text, or null when fatal and the bytes are not
 *          valid in that encoding
 */
function decodeWith(bytes, truncated, encoding, fatal) {
  const decoder = new TextDecoder(encoding, {fatal});
  try {
    return decoder.decode(bytes, {stream: true}) + (truncated ? '' : decoder.decode());
  } catch (e) {
    return null;
  }
}

/**
 * Reads a stream chunk after chunk until it ends or the limit is reached.
 * Once the limit is reached, the stream is cancelled, so that the rest of the
 * file is not transferred.
 *
 * @param {ReadableStreamDefaultReader} reader the response body's reader
 * @param {number} limit the most bytes read
 * @param {{chunks: Uint8Array[], read: number, truncated: boolean}} state the
 *          chunks read so far, their total size and whether the file was cut,
 *          updated in place
 * @returns {Promise<void>} resolved once the stream ended or was cut
 */
function readChunks(reader, limit, state) {
  return reader.read().then(({done, value}) => {
    if (done) {
      return;
    }
    const remaining = limit - state.read;
    if (value.length > remaining) {
      state.chunks.push(value.subarray(0, remaining));
      state.read += remaining;
      state.truncated = true;
      reader.cancel().catch(() => {
        // the bytes needed are read; a failed cancel changes nothing shown
      });
      return;
    }
    state.chunks.push(value);
    state.read += value.length;
    return readChunks(reader, limit, state);
  });
}

/**
 * Joins the chunks read into one array.
 *
 * @param {Uint8Array[]} chunks the chunks, in order
 * @param {number} length their total size
 * @returns {Uint8Array} the bytes, in order
 */
function concatenate(chunks, length) {
  const bytes = new Uint8Array(length);
  let offset = 0;
  chunks.forEach(chunk => {
    bytes.set(chunk, offset);
    offset += chunk.length;
  });
  return bytes;
}
