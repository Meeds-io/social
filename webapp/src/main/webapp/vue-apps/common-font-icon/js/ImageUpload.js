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
 * Uploads an image chosen in the browser.
 *
 * @param {File} file the image
 * @param {Number} maxFileSize the largest size accepted, in bytes
 * @param {Object} uploadService the platform's upload service
 * @returns {Promise<Object>} the upload's id, and the image's content as a data URL; rejected with an error
 *          that carries, for a file too big, the label's key and parameters
 */
export async function uploadImage(file, maxFileSize, uploadService) {
  if (file.size > maxFileSize) {
    throw Object.assign(new Error('The image is too big'), {
      labelKey: 'imageCropDrawer.tooBigFile.kilobytes.label',
      labelParams: {0: Math.ceil(file.size / 1024), 1: Math.floor(maxFileSize / 1024)},
    });
  }
  const [uploadId, url] = await Promise.all([uploadService.upload(file), readAsDataUrl(file)]);
  if (!uploadId) {
    throw new Error('The image was not uploaded');
  }
  return {uploadId, url};
}

/**
 * @param {File} file a file
 * @returns {Promise<String>} its content, as a data URL
 */
function readAsDataUrl(file) {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve(reader.result);
    reader.onerror = () => reject(reader.error);
    reader.readAsDataURL(file);
  });
}
