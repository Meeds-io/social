<!--
 This file is part of the Meeds project (https://meeds.io/).

 Copyright (C) 2020 - 2025 Meeds Association contact@meeds.io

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
-->
<template>
  <v-tooltip
    :disabled="!downloadDisabled"
    content-class="previewAttachmentDownloadTooltip"
    bottom>
    <template #activator="{ on }">
      <div class="previewAttachmentDownload d-inline-block" v-on="on">
        <v-btn
          id="preview-attachment-download"
          :href="downloadDisabled ? null : downloadUrl"
          :download="downloadDisabled ? null : filename"
          :disabled="downloadDisabled"
          :dark="downloadDisabled"
          :class="!isMobile && 'icon-large-size' || 'icon-medium-size'"
          :title="downloadDisabled ? null : $t('attachment.imageDownload')"
          :aria-label="downloadDisabled ? $t('attachment.download.disabled') : $t('attachment.imageDownload')"
          icon
          class="white--text ml-1">
          <i class="fas fa-download"></i>
        </v-btn>
      </div>
    </template>
    <span>{{ $t('attachment.download.disabled') }}</span>
  </v-tooltip>
</template>
<script>
export default {
  props: {
    attachment: {
      type: Object,
      default: null,
    },
    isMobile: {
      type: Boolean,
      default: false,
    },
  },
  computed: {
    filename() {
      return this.attachment?.filename;
    },
    downloadUrl() {
      return this.attachment?.downloadUrl;
    },
    downloadDisabled() {
      return !!this.attachment?.downloadDisabled;
    },
  },
};
</script>