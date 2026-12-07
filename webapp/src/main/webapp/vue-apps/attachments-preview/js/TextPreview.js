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

import {decodeBeginning, readBeginningBytes} from './FileReading.js';

/**
 * The most bytes of a text file the preview reads: a longer file shows its
 * beginning, with a note and the download link (EXO-96645). The text is shown
 * as it is, with no rendering, so the cap bounds the transfer and the page's
 * memory rather than a renderer's time.
 */
export const TEXT_PREVIEW_MAX_BYTES = 1024 * 1024;

/**
 * The names of the files the text preview shows, compared with the end of
 * the file's name whatever its case: such files are stored under many
 * mimetypes (text/plain, application/json, application/octet-stream…), so
 * their name selects the preview.
 */
export const TEXT_PREVIEW_FILE_EXTENSIONS = ['.txt', '.log', '.csv', '.tsv', '.json', '.xml', '.yml', '.yaml'];

/**
 * The encodings a text file with no UTF-16 byte order mark is read with, in
 * order: UTF-8 when the bytes are valid UTF-8, else Windows-1252, the usual
 * encoding of a text file written on Windows in a Western language, which
 * decodes any byte.
 */
const TEXT_ENCODINGS = ['utf-8', 'windows-1252'];

/**
 * Reads the beginning of a text file with the viewer's own session and
 * decodes it as UTF-16 when it starts with a UTF-16 byte order mark (as
 * Notepad's « Unicode » and Windows PowerShell's redirections write), else as
 * UTF-8, or as Windows-1252 when it is not valid UTF-8. A file longer than
 * the limit is cut at its last line break.
 *
 * @param {string} url the file's download address
 * @param {number} [limit] the most bytes read, TEXT_PREVIEW_MAX_BYTES by default
 * @returns {Promise<{text: string, truncated: boolean}>} the text read, and
 *          whether the file goes on beyond it
 */
export async function readTextBeginning(url, limit = TEXT_PREVIEW_MAX_BYTES) {
  const {bytes, truncated} = await readBeginningBytes(url, limit);
  return {text: decodeBeginning(bytes, truncated, encodingsOf(bytes)), truncated};
}

/**
 * Chooses the encodings to read a text file with from its first bytes: the
 * UTF-16 encoding its byte order mark names, which the decoder then drops,
 * else the UTF-8 then Windows-1252 chain.
 *
 * @param {Uint8Array} bytes the bytes read from the beginning of the file
 * @returns {string[]} the encodings to try, in order
 */
function encodingsOf(bytes) {
  if (bytes.length >= 2 && bytes[0] === 0xFF && bytes[1] === 0xFE) {
    return ['utf-16le'];
  } else if (bytes.length >= 2 && bytes[0] === 0xFE && bytes[1] === 0xFF) {
    return ['utf-16be'];
  }
  return TEXT_ENCODINGS;
}
