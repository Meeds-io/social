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
  <div class="position-relative overflow-hidden">
    <v-file-input
      v-if="!cropOptions"
      :key="fileInputKey"
      :id="fileInputId"
      ref="file"
      :accept="accept"
      class="position-absolute t-0 l-0 full-width pa-0 ma-0"
      prepend-icon=""
      hide-details
      hide-input
      @change="uploadFile" />
    <v-btn
      :loading="uploading"
      class="icon-image-input-upload position-relative z-index-two btn primary"
      border
      outlined
      @click="pickImage">
      {{ $t('iconImageInput.upload') }}
    </v-btn>
    <image-crop-drawer
      v-if="cropOptions"
      ref="cropDrawer"
      :crop-options="cropOptions"
      :max-file-size="maxFileSize"
      :max-image-width="512"
      :drawer-title="cropTitle"
      @apply="useCroppedImage" />
  </div>
</template>
<script>
import {uploadImage} from '../js/ImageUpload.js';

/**
 * « Upload », in an icon and image input: takes an image file as it is, or cropped in the platform's crop
 * drawer. Emits `image` with the image's content as a data URL, and what the host saves.
 */
export default {
  props: {
    cropOptions: {
      type: Object,
      default: null,
    },
    cropTitle: {
      type: String,
      default: null,
    },
    maxFileSize: {
      type: Number,
      default: 102400,
    },
    accept: {
      type: String,
      default: 'image/*',
    },
    fileInputId: {
      type: String,
      default: null,
    },
    /** Whether a file is being uploaded, synced */
    uploading: {
      type: Boolean,
      default: false,
    },
  },
  data: () => ({
    fileInputKey: 0,
  }),
  methods: {
    pickImage() {
      if (this.cropOptions) {
        this.$refs.cropDrawer.open();
      } else {
        this.$refs.file.$el.querySelector('input').click();
      }
    },
    /**
     * @param {Object} image the crop drawer's result
     * @returns {void}
     */
    useCroppedImage(image) {
      if (image?.src) {
        const mimeType = image.mimetype || image.src.substring(5, image.src.indexOf(';')) || 'image/png';
        this.$emit('image', image.src, {src: image.src, mimeType});
      }
    },
    /**
     * Uploads the chosen file, unless it is too big.
     *
     * @param {File} file the file, none when the choice was cancelled
     * @returns {Promise} settled once the image is given, or the failure shown
     */
    async uploadFile(file) {
      // A new field, so that the same file can be chosen again
      this.fileInputKey++;
      this.$root.$emit('close-alert-message');
      if (!file?.size) {
        return;
      }
      this.$emit('update:uploading', true);
      try {
        const {uploadId, url} = await uploadImage(file, this.maxFileSize, this.$uploadService);
        this.$emit('image', url, {uploadId, mimeType: file.type});
      } catch (e) {
        this.$root.$emit('alert-message', this.$t(e.labelKey || 'imageCropDrawer.uploadingError', e.labelParams), 'error');
      } finally {
        this.$emit('update:uploading', false);
      }
    },
  },
};
</script>
