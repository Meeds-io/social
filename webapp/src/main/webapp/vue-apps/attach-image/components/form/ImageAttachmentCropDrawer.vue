<!--
 This file is part of the Meeds project (https://meeds.io/).
 
 Copyright (C) 2020 - 2023 Meeds Association contact@meeds.io
 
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
  <image-crop-drawer
    ref="drawer"
    :drawer-title="$t('attachment.imageCropDrawer.title')"
    :src="imageCropperSrc"
    :max-file-size="maxFileSize"
    :max-image-width="maxImageWidth"
    :crop-options="cropOptions"
    :can-upload="canUpload"
    :back-icon="backIcon"
    :use-format="useFormat"
    :custom-format="!useFormat"
    :device-formats="deviceFormats"
    :use-frame="useFrame"
    :link="!noLink"
    alt
    @apply="forwardUpdate" />
</template>
<script>
export default {
  props: {
    cropOptions: {
      type: Object,
      default: () => ({
        aspectRatio: 1,
        viewMode: 1,
      }),
    },
    canUpload: {
      type: Boolean,
      default: false,
    },
    useFormat: {
      type: Boolean,
      default: false,
    },
    // Device formats and their orientation, for the hosts that render them: Image, Tabs and Slideshow
    deviceFormats: {
      type: Boolean,
      default: false,
    },
    useFrame: {
      type: Boolean,
      default: false,
    },
    backIcon: {
      type: Boolean,
      default: false,
    },
    embedded: {
      type: Boolean,
      default: false,
    },
    maxImageWidth: {
      type: Number,
      default: () => 1280,
    },
  },
  data: () => ({
    imageItem: null,
    maxFileSize: 20971520,
    noLink: false,
  }),
  computed: {
    imageCropperSrc() {
      let imageSrc = this.imageItem?.src || '';
      if (imageSrc.length) {
        imageSrc = imageSrc.split('?')[0];
      }
      return imageSrc;
    }
  },
  created() {
    document.addEventListener('attachments-image-open-crop-drawer', this.openAttachmentCropDrawer);
  },
  beforeDestroy() {
    document.removeEventListener('attachments-image-open-crop-drawer', this.openAttachmentCropDrawer);
  },
  methods: {
    openAttachmentCropDrawer(event) {
      const detail = event?.detail || {};
      const imageItem = detail.imageItem || detail;
      const noLink = detail?.noLink;
      this.open(imageItem, noLink);
    },
    open(imageItem, noLink) {
      this.imageItem = imageItem;
      this.noLink = !!noLink;
      this.$refs.drawer.open(this.imageItem);
    },
    forwardUpdate(data) {
      if (this.embedded) {
        this.$emit('update', {
          ...data,
          id: this.imageItem?.id || '',
          progress: 100,
          oldUploadId: this.imageItem?.uploadId || ''
        });
      } else {
        document.dispatchEvent(new CustomEvent('attachment-update', {detail: {
          ...data,
          id: this.imageItem?.id || '',
          progress: 100,
          oldUploadId: this.imageItem?.uploadId || ''
        }}));
      }
    }
  },
};
</script>
