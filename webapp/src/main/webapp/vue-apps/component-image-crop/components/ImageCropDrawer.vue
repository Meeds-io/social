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
  <div class="image-crop-drawer">
    <exo-drawer
      ref="drawer"
      v-model="drawer"
      :go-back-button="backIcon"
      :allow-expand="!noExpandIcon"
      id="cropperDrawer"
      right
      disable-pull-to-refresh
      @closed="resetCropper">
      <template #title>
        {{ $t(title) }}
      </template>
      <template v-if="drawer" #content>
        <v-card
          ref="imageCropperCanvasParent"
          v-resize="onCanvasResize"
          max-width="100%"
          class="pa-4 content-box-sizing overflow-hidden"
          flat>
          <div class="overflow-hidden position-relative">
            <div v-if="isImageGif" class="d-flex position-absolute full-width full-height mask-color z-index-one rounded">
              <div class="d-flex flex-column align-center flex ma-auto">
                <v-icon size="52" class="white--text mb-4">fa-ban</v-icon>
                <div class="white--text text-wrap">{{ $t('imageCropDrawer.gitImage.label.option') }}</div>
                <div class="white--text text-wrap">{{ $t('imageCropDrawer.gitImage.label.gif') }}</div>
              </div>
            </div>
            <div :class="isImageGif && 'filter-blur-3' || ''">
              <v-card
                :height="height"
                :width="width"
                :max-height="height"
                :max-width="maxWidth"
                :class="circle && 'cropper-circle' || rounded && 'cropper-rounded'"
                class="border-color mx-auto primary position-relative overflow-hidden"
                flat>
                <img
                  v-if="imageData && !isImageGif"
                  ref="imageCrop"
                  :src="imageData"
                  :width="format === 'custom' && 'auto' || `${width}px`"
                  :height="format === 'custom' && 'auto' || `${height}px`"
                  alt="Picture to crop">
              </v-card>
              <div class="d-flex mt-4">
                <div :title="$t('imageCropDrawer.uploadImage')" class="d-flex align-center flex-grow-0">
                  <v-file-input
                    v-if="displayUploadIcon"
                    :title="$t('imageCropDrawer.uploadImage')"
                    id="imageFileInput"
                    ref="imageFileInput"
                    accept="image/*"
                    prepend-icon="fas fa-camera z-index-two rounded-circle primary-border-color white py-1 ms-3"
                    class="file-selector pa-0 ma-0"
                    rounded
                    clearable
                    dense
                    @change="uploadFile" />
                  <v-btn
                    :title="$t('imageCropDrawer.resetCropper')"
                    id="cancelChanges"
                    icon
                    outlined
                    @click="resetCropperData()">
                    <v-icon size="18" class="fa-flip-horizontal">fas fa-ban</v-icon>
                  </v-btn>
                </div>
                <div class="d-flex flex-grow-1 d-flex align-center justify-end">
                  <v-btn
                    :title="$t('imageCropDrawer.moveRight')"
                    id="resetCropper"
                    icon
                    outlined
                    @click="move(-10, 0)">
                    <v-icon size="18" class="fa-flip-horizontal">fas fa-arrow-right</v-icon>
                  </v-btn>
                  <v-btn
                    :title="$t('imageCropDrawer.moveLeft')"
                    id="moveImageToLeft"
                    icon
                    outlined
                    @click="move(10, 0)">
                    <v-icon size="18" class="fa-flip-horizontal">fas fa-arrow-left</v-icon>
                  </v-btn>
                  <v-btn
                    :title="$t('imageCropDrawer.moveUp')"
                    id="moveImageToUp"
                    icon
                    outlined
                    @click="move(0, -10)">
                    <v-icon size="18" class="fa-flip-horizontal">fas fa-arrow-up</v-icon>
                  </v-btn>
                  <v-btn
                    :title="$t('imageCropDrawer.moveDown')"
                    id="moveImageToBottom"
                    icon
                    outlined
                    @click="move(0, 10)">
                    <v-icon size="18" class="fa-flip-horizontal">fas fa-arrow-down</v-icon>
                  </v-btn>
                  <v-btn
                    :title="$t('imageCropDrawer.rotateRight')"
                    id="rotateImageToRight"
                    icon
                    outlined
                    @click="rotateRight">
                    <v-icon size="18" class="fa-flip-horizontal">fas fa-undo</v-icon>
                  </v-btn>
                  <v-btn
                    :title="$t('imageCropDrawer.rotateLeft')"
                    id="rotateImageToLeft"
                    icon
                    outlined
                    @click="rotateLeft">
                    <v-icon size="18">fas fa-undo</v-icon>
                  </v-btn>
                </div>
              </div>
              <div class="d-flex mt-4">
                <div class="flex-grow-0 pt-1 pe-2">
                  {{ $t('imageCropDrawer.zoom') }}
                </div>
                <div class="flex-grow-1 d-flex">
                  <v-btn
                    :title="$t('imageCropDrawer.zoomOut')"
                    id="zoomImageOut"
                    icon
                    outlined
                    @click="zoom -= stepZoom">
                    <v-icon size="18">fas fa-minus</v-icon>
                  </v-btn>
                  <v-slider
                    v-model="zoom"
                    :step="stepZoom"
                    :min="minZoom"
                    :max="maxZoom"
                    class="mx-n1" />
                  <v-btn
                    :title="$t('imageCropDrawer.zoomIn')"
                    id="zoomImageIn"
                    icon
                    outlined
                    @click="zoom += stepZoom">
                    <v-icon size="18">fas fa-search-plus</v-icon>
                  </v-btn>
                </div>
              </div>
            </div>
          </div>
          <div
            v-if="devicePreviewShown"
            id="imageCropDevicePreview"
            class="d-flex justify-center mt-4">
            <image-frame-view
              :format="format"
              :orientation="orientation"
              :frame="devicePreviewFrame"
              :style="{maxWidth: orientation === 'vertical' && '120px' || '240px'}">
              <img
                :src="devicePreview"
                alt=""
                class="d-block full-width fill-height"
                style="object-fit: cover">
            </image-frame-view>
          </div>
          <image-crop-formats
            v-if="useFormat"
            v-model="format"
            :orientation="orientation"
            :formats="imageDisplayFormats"
            :use-frame="useFrame"
            @orientation="orientation = $event"
            @edit-frame="openFrameDrawer" />
          <div v-if="link" class="d-flex flex-column mt-4">
            <label
              for="linkUrlInput"
              class="pt-1 pe-2 d-flex align-center mb-2 flex-grow-1 flex-shrink-1 text-truncate text-color">
              {{ $t('imageCropDrawer.link.title') }}
            </label>
            <v-text-field
              id="linkUrl"
              name="linkUrl"
              v-model="linkUrl"
              :placeholder="$t('imageCropDrawer.link.placeholder')"
              :rules="rules.url"
              class="border-box-sizing width-auto pt-0"
              type="text"
              outlined
              dense />
            <section-anchor-suggestions
              :value="linkUrl"
              @select="linkUrl = $event" />
            <div class="d-flex mb-2 mt-4">
              <label for="OpenSameTab" class="d-flex align-center flex-grow-1 flex-shrink-1 text-truncate text-color">
                {{ $t('imageCropDrawer.link.target') }}
              </label>
              <v-switch
                v-model="linkTarget"
                :true-value="''"
                :false-value="'_blank'"
                :aria-checked="linkTarget === '' ? 'true' : 'false'"
                class="my-0 me-n3 pa-0"
                dense
                hide-details />
            </div>
          </div>
          <div v-if="alt" class="d-flex flex-column mt-4">
            <div class="flex-grow-0 pt-1 pe-2">
              {{ $t('imageCropDrawer.altText.title') }}
            </div>
            <div class="flex-grow-1 d-flex">
              <extended-textarea
                v-model="alternativeText"
                :max-length="altTextMaxLength"
                :placeholder="$t('imageCropDrawer.altText.placeholder')"
                extra-class="width-auto"
                class="pt-0" />
            </div>
          </div>
        </v-card>
      </template>
      <template #footer>
        <div class="d-flex">
          <v-spacer />
          <v-btn
            id="imageCropDrawerCancel"
            class="btn me-2"
            @click="close">
            {{ $t('imageCropDrawer.cancel') }}
          </v-btn>
          <v-btn
            :disabled="!imageData || !isValidLink"
            :loading="sendingImage"
            id="imageCropDrawerApply"
            class="btn btn-primary"
            @click="apply">
            {{ $t('imageCropDrawer.apply') }}
          </v-btn>
        </div>
      </template>
    </exo-drawer>
    <image-frame-drawer
      v-if="useFrame"
      ref="frameDrawer"
      @apply="frame = $event" />
  </div>
</template>
<script>
export default {
  props: {
    value: {
      type: Object,
      default: null,
    },
    src: {
      type: Object,
      default: null,
    },
    maxImageWidth: {
      type: Number,
      default: () => 1280,
    },
    altTextMaxLength: {
      type: Number,
      default: () => 1000,
    },
    useFormat: {
      type: Boolean,
      default: false,
    },
    customFormat: {
      type: Boolean,
      default: false,
    },
    // Adds the device formats and their orientation to the format cards: Image, Tabs and Slideshow only
    deviceFormats: {
      type: Boolean,
      default: false,
    },
    // Adds the 'Edit frame' drawer, opened from the format title
    useFrame: {
      type: Boolean,
      default: false,
    },
    backIcon: {
      type: Boolean,
      default: false,
    },
    noExpandIcon: {
      type: Boolean,
      default: false,
    },
    drawerTitle: {
      type: String,
      default: null,
    },
    maxFileSize: {
      type: Number,
      default: () => 102400,
    },
    circle: {
      type: Boolean,
      default: false,
    },
    canUpload: {
      type: Boolean,
      default: true,
    },
    alt: {
      type: Boolean,
      default: false,
    },
    link: {
      type: Boolean,
      default: false,
    },
    defaultFormat: {
      type: String,
      default: () => 'landscape',
    },
    rounded: {
      type: Boolean,
      default: false,
    },
    cropOptions: {
      type: Object,
      default: () => ({
        aspectRatio: 16 / 9,
      }),
    }
  },
  data: () => ({
    drawer: false,
    format: null,
    zoom: 1,
    stepZoom: 0.1,
    minZoom: 1,
    maxZoom: 2,
    maxWidth: 850,
    width: 388,
    cropper: null,
    cropperReady: false,
    imageData: null,
    resetInput: false,
    sendingImage: false,
    alternativeText: null,
    mimetype: null,
    checkFormat: false,
    imageAspectRatio: 0,
    linkUrl: null,
    linkTarget: '',
    orientation: null,
    frame: null,
    devicePreview: null,
    devicePreviewTimeout: null,
  }),
  computed: {
    aspectRatio() {
      return this.formaCropOptions?.aspectRatio || 1;
    },
    maxImageHeight() {
      return this.maxImageWidth && this.aspectRatio * this.maxImageWidth;
    },
    height() {
      return parseInt((this.width + 32) * 9 / 16) - 32;
    },
    displayUploadIcon() {
      return !this.resetInput && this.canUpload;
    },
    isImageGif() {
      return this.mimetype && this.mimetype === 'image/gif';
    },
    isVectorImage() {
      return (this.getBase64Mimetype(this.imageData) || this.mimetype) === 'image/svg+xml';
    },
    imageDisplayFormats() {
      return [{
        value: 'custom',
        text: this.$t('imageCropDrawer.custom'),
        width: 50,
        height: 20,
        widthLabel: 'X',
        heightLabel: 'Y',
      },{
        value: 'landscape',
        text: this.$t('imageCropDrawer.landscape'),
        width: 80,
        widthLabel: '8',
        height: 10,
        heightLabel: '1',
      },{
        value: 'portrait',
        text: this.$t('imageCropDrawer.portrait'),
        width: 30,
        widthLabel: '3',
        height: 40,
        heightLabel: '4',
      },{
        value: 'square',
        text: this.$t('imageCropDrawer.square'),
        width: 35,
        widthLabel: '1',
        height: 35,
        heightLabel: '1',
      }, ...(this.deviceFormats && this.deviceDisplayFormats || [])];
    },
    deviceDisplayFormats() {
      const horizontal = this.orientation !== 'vertical';
      return [{
        value: 'phone',
        text: this.$t('imageCropDrawer.phone'),
        icon: 'fas fa-mobile-alt',
        rotate: horizontal,
      }, {
        value: 'tablet',
        text: this.$t('imageCropDrawer.tablet'),
        icon: 'fas fa-tablet-alt',
        rotate: horizontal,
      }, {
        value: 'laptop',
        text: this.$t('imageCropDrawer.laptop'),
        icon: 'fas fa-laptop',
      }, {
        value: 'browser',
        text: this.$t('imageCropDrawer.browserWindow'),
        icon: 'far fa-window-maximize',
      }].map(item => ({
        ...item,
        ratio: this.$imageFormatUtils.getDeviceScreenRatio(item.value, this.orientation),
      }));
    },
    selectedFormat() {
      return this.useFormat && this.imageDisplayFormats.find(f => f.value === this.format);
    },
    formatCropOptions() {
      return this.selectedFormat
      && this.selectedFormat !== 'custom'
      && {
        ...this.cropOptions,
        aspectRatio: this.selectedFormat.ratio || this.selectedFormat.width / this.selectedFormat.height,
      }
      || this.cropOptions;
    },
    isValidLink() {
      try {
        return !this.link || !this.linkUrl || !!this.$utils.toLinkUrl(this.linkUrl, {
          urls: true,
          email: true,
          phone: true,
          anchors: true,
        })?.length;
      } catch (e) {
        return false;
      }
    },
    rules() {
      return {
        url: [
          () => this.isValidLink || this.$t('imageCropDrawer.invalidLink'),
        ],
      };
    },
    title() {
      return this.drawerTitle || 'imageCropDrawer.defaultTitle';
    },
    // The crop, shown inside the device frame of the selected device format
    devicePreviewShown() {
      return this.useFormat && this.deviceFormats && !!this.devicePreview
        && this.$imageFormatUtils.isDeviceFormat(this.format);
    },
    devicePreviewFrame() {
      return {frameColor: this.frame?.frameColor};
    },
  },
  watch: {
    format() {
      this.orientation = this.$imageFormatUtils.getOrientation(this.format, this.orientation);
      this.refreshDevicePreview();
    },
    imageData() {
      if (this.drawer) {
        this.resetCropper();
        this.init();
      }
    },
    sendingImage(newVal, oldVal) {
      if (this.sendingImage) {
        this.$refs?.drawer?.startLoading();
      } else {
        this.$refs?.drawer?.endLoading();
      }
      if (this.useFormat && oldVal && !newVal) {
        this.checkFormat = true;
      }
    },
    zoom(newVal, oldVal) {
      if (newVal !== oldVal) {
        this.zoomOut(newVal - oldVal);
      }
    },
    width(newVal, oldVal) {
      if (newVal !== oldVal) {
        this.$nextTick().then(() => this.init(true));
      }
    },
    formatCropOptions() {
      this.resetCropper();
      this.init();
    },
    cropperReady() {
      if (this.checkFormat && this.cropperReady) {
        this.checkFormat = false;
        this.imageAspectRatio = this.cropper?.getImageData?.()?.aspectRatio;
      }
    },
  },
  methods: {
    open(imageItem) {
      this.imageData = imageItem?.src || this.src || null;
      this.mimetype = imageItem?.mimetype || imageItem?.data &&  this.getBase64Mimetype(imageItem?.data) || null;
      this.alternativeText = imageItem?.altText || null;
      this.linkUrl = imageItem?.linkUrl || null;
      this.linkTarget = imageItem?.linkTarget || '';
      this.format = imageItem?.format || ((this.useFormat || this.customFormat) && 'custom') || 'landscape';
      this.orientation = this.$imageFormatUtils.getOrientation(this.format, imageItem?.orientation);
      this.frame = imageItem?.frame || null;
      this.$nextTick().then(() => {
        this.$refs.drawer.open();
        window.setTimeout(() => {
          this.resetCropper();
          this.init();
        }, 50);
      });
    },
    close() {
      this.$refs.drawer.close();
    },
    onCanvasResize() {
      window.setTimeout(() => {
        this.computeWidthSize();
      }, 200); // Wait for animation to finish to compute real width
    },
    init(avoidChangingWidth) {
      if (this.imageData && this.drawer) {
        if (!avoidChangingWidth) {
          this.computeWidthSize();
        }
        this.cropperReady = false;
        this.$nextTick()
          .then(() => {
            if (this.cropper) {
              if (this.format === 'custom') {
                this.cropper.minCropBoxWidth = null;
                this.cropper.minCropBoxHeight = null;
              } else {
                this.cropper.minCropBoxWidth = this.width;
                this.cropper.minCropBoxHeight = this.height;
              }
              this.cropper.aspectRatio = this.formatCropOptions?.aspectRatio || null;
              if (this.cropper.onResize) {
                this.cropper.onResize();
              }
              this.cropperReady = true;
              this.refreshDevicePreview();
            } else {
              const cropperOptions = {
                autoCropArea: 1,
                minCropBoxWidth: this.width,
                minCropBoxHeight: this.height,
                ...this.formatCropOptions,
                ready: () => {
                  this.cropperReady = true;
                  this.refreshDevicePreview();
                },
                crop: () => this.refreshDevicePreview(),
              };
              if (this.format === 'custom') {
                cropperOptions.minCropBoxWidth = null;
                cropperOptions.minCropBoxHeight = null;
                cropperOptions.aspectRatio = null;
              }
              this.zoom = 1;
              this.cropper = new Cropper(this.$refs.imageCrop, cropperOptions);
            }
          });
      } else {
        this.resetCropper();
      }
    },
    resetCropper() {
      this.cropperReady = false;
      this.devicePreview = null;
      if (this.cropper) {
        this.cropper.destroy();
        this.cropper = null;
      }
      this.zoom = 1;
      this.resetInput = true;
      this.$nextTick().then(() => this.resetInput = false);
    },
    computeWidthSize() {
      if (this.$refs.imageCropperCanvasParent) {
        this.width = Math.min(this.$refs.imageCropperCanvasParent.$el.clientWidth, this.maxWidth) - 32;
      }
    },
    rotateRight() {
      if (this.cropperReady) {
        this.cropper.rotate(45);
      }
    },
    rotateLeft() {
      if (this.cropperReady) {
        this.cropper.rotate(-45);
      }
    },
    move(x, y) {
      if (this.cropperReady) {
        this.cropper.move(x, y);
      }
    },
    zoomOut(value) {
      if (this.cropperReady) {
        this.cropper.zoom(value);
      }
    },
    resetCropperData() {
      this.cropper?.reset?.();
    },
    apply() {
      if (this.isImageGif) {
        this.close();
      } else {
        this.uploadCroppedImage()
          .then(() => this.close());
      }
    },
    uploadCroppedImage() {
      this.$root.$emit('close-alert-message');
      this.sendingImage = true;
      const self = this;
      return new Promise((resolve, reject) => {
        this.getCroppedCanvas()
          .toBlob((blob) => {
            if (blob.size > this.maxFileSize) {
              if (this.maxFileSize < 1024) {
                this.$root.$emit('alert-message', this.$t('imageCropDrawer.tooBigFile.bytes.label', {
                  0: blob.size,
                  1: this.maxFileSize,
                }), 'error');
              } else if (this.maxFileSize < (1024 * 1024)) {
                this.$root.$emit('alert-message', this.$t('imageCropDrawer.tooBigFile.kilobytes.label', {
                  0: Number.parseFloat(blob.size / 1024).toFixed(2).replace('.00', ''),
                  1: parseInt(this.maxFileSize / 1024),
                }), 'error');
              } else {
                this.$root.$emit('alert-message', this.$t('imageCropDrawer.tooBigFile.megabytes.label', {
                  0: Number.parseFloat(blob.size / 1024 / 1024).toFixed(2).replace('.00', ''),
                  1: parseInt(this.maxFileSize / 1024 / 1024),
                }), 'error');
              }
              this.sendingImage = false;
              return;
            }
            const mimetype = this.mimetype || blob.type || 'image/png';
            const extension = mimetype.split('/')[1];
            const file = new File([blob], `cropped.${extension}`, { type: mimetype });
            this.$uploadService.upload(file)
              .then(uploadId => {
                if (uploadId) {
                  const reader = new FileReader();
                  reader.onload = (e) => {
                    self.$emit('data', e.target.result);
                    this.$emit('apply',  {
                      src: e.target.result || '',
                      uploadId: uploadId,
                      altText: this.alternativeText || '',
                      linkUrl: this.linkUrl || '',
                      linkTarget: this.linkTarget || '',
                      format: this.format || '',
                      orientation: this.$imageFormatUtils.getOrientation(this.format, this.orientation) || '',
                      frame: this.$imageFormatUtils.normalizeFrame(this.frame),
                      mimetype: this.mimetype || ''
                    });
                    self.$forceUpdate();
                  };
                  reader.readAsDataURL(blob);
                  this.$emit('input', uploadId);
                  resolve(uploadId);
                } else {
                  this.$root.$emit('alert-message', this.$t('imageCropDrawer.uploadingError'), 'error');
                  reject(this.$t('imageCropDrawer.uploadingError'));
                }
              })
              .catch(error => {
                this.$root.$emit('alert-message', this.$t(String(error)), 'error');
                reject(error);
              })
              .finally(() => this.sendingImage = false);
          }, null, 1);
      });
    },
    getCroppedCanvas() {
      if (this.circle) {
        const croppedCanvas = this.cropper.getCroppedCanvas(this.croppedCanvasOptions(2));
        const width = croppedCanvas.width;
        const height = croppedCanvas.height;

        const canvas = document.createElement('canvas');
        canvas.width = width;
        canvas.height = height;

        const context = canvas.getContext('2d');
        context.imageSmoothingEnabled = true;
        context.imageSmoothingQuality = 'high';
        context.drawImage(croppedCanvas, 0, 0, width, height);
        context.globalCompositeOperation = 'destination-in';
        context.beginPath();
        context.arc(width / 2, height / 2, Math.min(width, height) / 2, 0, 2 * Math.PI, true);
        context.fill();
        return canvas;
      } else {
        return this.cropper.getCroppedCanvas(this.croppedCanvasOptions(1));
      }
    },
    croppedCanvasOptions(scale) {
      if (!this.maxImageWidth) {
        return {};
      }
      const options = {
        maxWidth: this.maxImageWidth * scale,
        maxHeight: this.maxImageHeight * scale,
        imageSmoothingQuality: 'high',
      };
      if (this.isVectorImage && !this.circle) {
        options.minWidth = options.maxWidth;
      }
      return options;
    },
    uploadFile(file) {
      this.$root.$emit('close-alert-message');
      if (file?.size) {
        if (file.type && file.type.indexOf('image/') !== 0) {
          this.$root.$emit('alert-message', this.$t('imageCropDrawer.mustImage.label'), 'error');
          return;
        }
        const self = this;
        const reader = new FileReader();
        this.sendingImage = true;
        reader.onload = e => {
          self.imageData = e.target.result;
          this.sendingImage = false;
          self.$forceUpdate();
        };
        reader.readAsDataURL(file);
      }
    },
    refreshDevicePreview() {
      if (!this.useFormat || !this.deviceFormats || !this.$imageFormatUtils.isDeviceFormat(this.format)) {
        this.devicePreview = null;
        return;
      }
      window.clearTimeout(this.devicePreviewTimeout);
      this.devicePreviewTimeout = window.setTimeout(() => {
        this.devicePreview = this.cropperReady
          && this.cropper?.getCroppedCanvas?.({maxWidth: 480, maxHeight: 480})?.toDataURL?.()
          || null;
      }, 150);
    },
    openFrameDrawer() {
      const preview = this.cropperReady && this.cropper?.getCroppedCanvas?.({maxWidth: 800, maxHeight: 800})?.toDataURL?.();
      this.$refs.frameDrawer.open(this.frame, preview || this.imageData, this.format, this.orientation);
    },
    getBase64Mimetype(dataUrl) {
      let mimetype = null;
      if (typeof dataUrl !== 'string') {
        return mimetype;
      }
      const dataMimetype = dataUrl.match(/data:([a-zA-Z0-9]+\/[a-zA-Z0-9-.+]+).*,.*/);
      if (dataMimetype && dataMimetype.length) {
        mimetype = dataMimetype[1];
      }
      return mimetype;
    }
  },
};
</script>
