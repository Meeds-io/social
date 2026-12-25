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
  <div :id="id" class="icon-image-input d-flex flex-nowrap align-center">
    <icon-image-preview
      :icon="icon || defaultIcon"
      :image-url="previewUrl"
      class="icon-image-input-preview flex-grow-0 flex-shrink-0 me-4" />
    <font-icon-input
      :value="previewUrl ? null : icon"
      class="icon-image-input-choose my-auto me-4"
      button-label="iconImageInput.choose"
      no-default
      no-label
      no-icon
      @input="chooseIcon" />
    <icon-image-upload
      :crop-options="cropOptions"
      :crop-title="cropTitle"
      :max-file-size="maxFileSize"
      :accept="accept"
      :file-input-id="fileInputId"
      :uploading.sync="uploading"
      @image="useImage" />
    <v-btn
      v-if="!uploading && canRestore"
      :title="$t('iconImageInput.restoreDefault')"
      :aria-label="$t('iconImageInput.restoreDefault')"
      class="icon-image-input-restore ms-2"
      icon
      @click="restoreDefault">
      <v-icon size="24">fa-undo</v-icon>
    </v-btn>
  </div>
</template>
<script>
/**
 * The choice of an icon or an image, one replacing the other: a preview, « Choose » for an icon, « Upload »
 * for an image, and « Restore default » once either is chosen. The image is uploaded as it is, or cropped in
 * the platform's crop drawer when crop options are given: the page then loads the imageCropper module.
 *
 * Events: `update:icon` with the icon's name, or null; `image` with the new image, or null once it is
 * removed; `restore-default` after both, for a host that stores a default icon.
 */
export default {
  props: {
    id: {
      type: String,
      default: null,
    },
    /** The icon's name, null when there is none, synced */
    icon: {
      type: String,
      default: null,
    },
    /** The image shown until another one is chosen */
    imageUrl: {
      type: String,
      default: null,
    },
    /** The icon shown when there is neither an icon nor an image */
    defaultIcon: {
      type: String,
      default: 'far fa-square',
    },
    /** Cropper.js options: when given, the image is cropped and its content given, instead of an upload id */
    cropOptions: {
      type: Object,
      default: null,
    },
    /** The key of the crop drawer's title */
    cropTitle: {
      type: String,
      default: null,
    },
    /** The largest file accepted, in bytes */
    maxFileSize: {
      type: Number,
      default: 102400,
    },
    /** The file types offered when the image isn't cropped */
    accept: {
      type: String,
      default: 'image/*',
    },
    fileInputId: {
      type: String,
      default: null,
    },
  },
  data: () => ({
    newImageUrl: null,
    uploading: false,
  }),
  computed: {
    previewUrl() {
      return this.newImageUrl || this.imageUrl;
    },
    canRestore() {
      return !!this.previewUrl || !!this.icon && this.icon !== this.defaultIcon;
    },
  },
  methods: {
    /**
     * Takes an icon, in place of the image.
     *
     * @param {String} icon the icon's name
     * @returns {void}
     */
    chooseIcon(icon) {
      this.newImageUrl = null;
      this.$emit('image', null);
      this.$emit('update:icon', icon);
    },
    /**
     * Removes the icon and the image.
     *
     * @returns {void}
     */
    restoreDefault() {
      this.chooseIcon(null);
      this.$emit('restore-default');
    },
    /**
     * Shows a new image and gives it to the host, in place of the icon.
     *
     * @param {String} url the image's content, as a data URL
     * @param {Object} image what the host saves
     * @returns {void}
     */
    useImage(url, image) {
      this.newImageUrl = url;
      this.$emit('update:icon', null);
      this.$emit('image', image);
    },
  },
};
</script>
