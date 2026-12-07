/*
 * This file is part of the Meeds project (https://meeds.io/).
 * 
 * Copyright (C) 2020 - 2025 Meeds Association contact@meeds.io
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

import {TEXT_PREVIEW_FILE_EXTENSIONS} from './js/TextPreview.js';

extensionRegistry.registerExtension('Preview', 'previewExtensions', {
  id: 'image-preview',
  fileType: 'image',
  rank: 10,
  componentOptions: {
    vueComponent: Vue.options.components['attachments-image-preview'],
  },
});

// A Markdown file is often stored as text/plain or application/octet-stream
// (the platform's mimetype resolver has no md entry): its name's extension
// selects this preview too (EXO-94929)
extensionRegistry.registerExtension('Preview', 'previewExtensions', {
  id: 'markdown-preview',
  fileType: 'markdown',
  fileExtensions: ['.md', '.markdown'],
  rank: 15,
  componentOptions: {
    vueComponent: Vue.options.components['attachments-markdown-preview'],
  },
});

// A plain text file (.txt, .log, .csv, .json…) is stored under many
// mimetypes, so only its name's extension selects this preview (EXO-96645).
// It declares no fileType: a mimetype match would come before the Markdown
// preview's name match and take a .md stored as text/plain.
extensionRegistry.registerExtension('Preview', 'previewExtensions', {
  id: 'text-preview',
  fileExtensions: TEXT_PREVIEW_FILE_EXTENSIONS,
  rank: 16,
  componentOptions: {
    vueComponent: Vue.options.components['attachments-text-preview'],
  },
});

extensionRegistry.registerExtension('Preview', 'previewExtensions', {
  id: 'default-preview',
  rank: 20,
  default: true,
  componentOptions: {
    vueComponent: Vue.options.components['attachments-default-preview'],
  },
});

extensionRegistry.registerComponent('PreviewAction', 'previewActionExtensions', {
  id: 'preview-close-action',
  vueComponent: Vue.options.components['attachment-preview-close-action'],
  rank: 100,
});

extensionRegistry.registerComponent('PreviewAction', 'previewActionExtensions', {
  id: 'preview-download-action',
  vueComponent: Vue.options.components['attachment-preview-download-action'],
  rank: 50,
});
