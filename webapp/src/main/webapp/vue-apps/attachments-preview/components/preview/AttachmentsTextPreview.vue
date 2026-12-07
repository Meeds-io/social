<!--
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
-->
<template>
  <attachments-default-preview
    v-if="error"
    :attachment="attachment"
    :error-message="$t('attachment.text.unreadable')" />
  <v-card
    v-else
    :height="height"
    flat
    class="textPreview overflow-y-auto text-start pa-4 pa-sm-8"
    style="box-sizing: border-box">
    <div
      v-if="loading"
      class="d-flex full-height align-center justify-center">
      <v-progress-circular
        :aria-label="$t('attachment.text.loading')"
        color="primary"
        indeterminate />
    </div>
    <template v-else>
      <pre
        class="textPreviewContent text-break ma-0"
        style="white-space: pre-wrap">{{ text }}</pre>
      <v-divider v-if="truncated" class="mt-6" />
      <div
        v-if="truncated"
        class="textPreviewTruncated d-flex flex-wrap align-center pt-4">
        <span class="me-2">{{ $t('attachment.text.truncated') }}</span>
        <v-btn
          :href="attachment.downloadUrl"
          :download="attachment.filename"
          color="primary"
          text>
          {{ $t('attachment.downloadFile') }}
        </v-btn>
      </div>
    </template>
  </v-card>
</template>
<script>
import {readTextBeginning} from '../../js/TextPreview.js';

export default {
  props: {
    attachment: {
      type: Object,
      default: null,
    },
  },
  data: () => ({
    loading: true,
    error: false,
    text: '',
    truncated: false,
  }),
  computed: {
    /**
     * Whether the screen is a phone's or a tablet's, as the other previews
     * tell it.
     *
     * @returns {boolean} true on a small, extra-small or medium breakpoint
     */
    isMobile() {
      return this.$vuetify.breakpoint.name === 'sm' || this.$vuetify.breakpoint.name === 'xs' || this.$vuetify.breakpoint.name === 'md';
    },
    /**
     * The preview's height, a little lower on a phone or a tablet.
     *
     * @returns {string} the card's height, as a viewport share
     */
    height() {
      return this.isMobile ? '75vh' : '80vh';
    },
  },
  /**
   * Starts reading the file as soon as the preview is created.
   *
   * @returns {void}
   */
  created() {
    this.load();
  },
  methods: {
    /**
     * Reads the beginning of the file with the viewer's own session. The text
     * is shown through text interpolation, never as HTML, so whatever markup
     * the file holds is shown as written. A file that cannot be read shows the
     * default preview with an error.
     *
     * @returns {Promise<void>} resolved once the file is shown
     */
    async load() {
      this.loading = true;
      this.error = false;
      try {
        const file = await readTextBeginning(this.attachment?.downloadUrl);
        this.text = file.text;
        this.truncated = file.truncated;
      } catch (e) {
        console.warn('Error while previewing a text file', e); // eslint-disable-line no-console
        this.error = true;
      } finally {
        this.loading = false;
      }
    },
  },
};
</script>
