<!--

 This file is part of the Meeds project (https://meeds.io/).

 Copyright (C) 2026 Meeds Association contact@meeds.io

 This program is free software; you can redistribute it and/or
 modify it under the terms of the GNU Lesser General Public
 License as published by the Free Software Foundation; either
 version 3 of the License, or (at your option) any later version.

 This program is distributed in the hope that it will be useful,
 but WITHOUT ANY WARRANTY; without even the implied warranty of
 MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 Lesser General Public License for more details.

 You should have received a copy of the GNU Lesser General Public License
 along with this program; if not, write to the Free Software Foundation,
 Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.

-->
<template>
  <div class="text-start">
    <div class="d-flex align-center mb-2">
      <div class="text-header text-start flex-grow-1">{{ $t('topBar.navigation.settings.card.show') }}</div>
      <v-switch
        id="topBarMenuCardShow"
        :input-value="!!card.show"
        :aria-label="$t('topBar.navigation.settings.card.show')"
        class="my-0 ms-auto"
        hide-details
        @change="setShow" />
    </div>
    <template v-if="card.show">
      <div class="text-header mb-2">{{ $t('topBar.navigation.settings.card.image') }}</div>
      <input
        id="topBarMenuCardImageFile"
        ref="file"
        :aria-label="$t('topBar.navigation.settings.card.uploadImage')"
        type="file"
        hidden
        :accept="imageTypes.join()"
        @change="chooseImage">
      <div v-if="image" class="position-relative mb-4">
        <img
          :src="image"
          :alt="$t('topBar.navigation.settings.card.image')"
          class="topbar-menu-card-preview d-block border-radius">
        <v-btn
          id="topBarMenuCardImageDelete"
          :title="$t('topBar.navigation.settings.card.deleteImage')"
          :aria-label="$t('topBar.navigation.settings.card.deleteImage')"
          class="topbar-menu-card-preview-delete white position-absolute"
          icon
          @click="changeImage(pageName, null, null)">
          <v-icon size="16" class="error--text">fa-trash</v-icon>
        </v-btn>
      </div>
      <v-btn
        v-else
        id="topBarMenuCardImageUpload"
        class="topbar-menu-card-upload border-color border-radius mb-4"
        block
        text
        @click="$refs.file.click()">
        <v-icon size="18" class="icon-default-color me-2">fa-upload</v-icon>
        <span class="text-body text-none">{{ $t('topBar.navigation.settings.card.uploadImage') }}</span>
      </v-btn>
      <template v-if="translationsReady">
        <div
          v-for="name in texts"
          :key="`${pageName}-${name}`"
          class="mb-4">
          <label :for="`topBarMenuCard-${name}`" class="text-header d-block mb-2">
            {{ $t(`topBar.navigation.settings.card.${name}`) }}
          </label>
          <translation-text-field
            :id="`topBarMenuCard-${name}`"
            :value="card[name]"
            :field-name="name"
            :drawer-title="`topBar.navigation.settings.card.${name}`"
            :maxlength="name === 'text' ? 1000 : 255"
            back-icon
            no-expand-icon
            @input="setField(name, {...$event})" />
        </div>
      </template>
      <label for="topBarMenuCardUrl" class="text-header d-block mb-2">
        {{ $t('topBar.navigation.settings.card.url') }}
      </label>
      <v-text-field
        id="topBarMenuCardUrl"
        :value="card.url"
        :error-messages="card.url && !validUrl && $t('topBar.navigation.settings.card.urlError') || null"
        :hide-details="!card.url || validUrl"
        class="border-box-sizing width-auto pt-0 mb-2"
        maxlength="2000"
        placeholder="https://"
        type="text"
        outlined
        dense
        @input="setField('url', ($event || '').trim())" />
      <v-checkbox
        id="topBarMenuCardSameTab"
        :input-value="!!card.sameTab"
        :label="$t('topBar.navigation.settings.card.sameTab')"
        class="my-0 pt-0 mb-4"
        hide-details
        @change="setSameTab" />
      <div class="text-header mb-2">{{ $t('topBar.navigation.settings.card.color') }}</div>
      <color-picker
        id="topBarMenuCardColor"
        :value="card.color || ''"
        :placeholder="primaryColor"
        :restore-label="card.color && $t('topBar.navigation.settings.restoreColor') || null"
        :aria-label="$t('topBar.navigation.settings.card.color')"
        @input="setField('color', $event)"
        @restore="setField('color', null)" />
    </template>
  </div>
</template>
<script>
import { COLOR_PATTERN } from '../js/PreferenceValues.js';
import { CARD_TEXTS, isCardUrl } from '../js/TopBarMenuCards.js';

const MAX_IMAGE_SIZE_MB = 2;
// the types the server accepts
const IMAGE_TYPES = ['image/png', 'image/jpeg', 'image/gif', 'image/webp'];

export default {
  props: {
    // the page of the top bar whose card is edited
    pageName: {
      type: String,
      default: null,
    },
    card: {
      type: Object,
      default: () => ({}),
    },
    image: {
      type: String,
      default: null,
    },
  },
  data: () => ({
    texts: CARD_TEXTS,
    imageTypes: IMAGE_TYPES,
    translationsReady: false,
    changingImage: false,
  }),
  computed: {
    validUrl() {
      return isCardUrl(this.card.url);
    },
    primaryColor() {
      const color = getComputedStyle(document.body).getPropertyValue('--allPagesPrimaryColor')?.trim?.();
      return COLOR_PATTERN.test(color || '') ? color : null;
    },
  },
  watch: {
    // choosing or deleting the image replaces the button that has the focus: the one that takes its place gets it
    image() {
      if (this.changingImage) {
        this.changingImage = false;
        this.$nextTick(() => document.getElementById(this.image ? 'topBarMenuCardImageDelete' : 'topBarMenuCardImageUpload')?.focus());
      }
    },
  },
  created() {
    // loaded for the editors only: the menu is on every page
    window.require(['SHARED/translationField'], () => this.translationsReady = true);
  },
  methods: {
    setField(name, value) {
      this.$emit('update-card', {pageName: this.pageName, name, value});
    },
    setShow(value) {
      this.setField('show', !!value);
      this.resyncChecked('topBarMenuCardShow', value);
    },
    setSameTab(value) {
      this.setField('sameTab', !!value);
      this.resyncChecked('topBarMenuCardSameTab', value);
    },
    // The input keeps the checked state it rendered with once clicked: it is set again when the click is over, so a
    // screen reader announces the new state
    resyncChecked(id, value) {
      window.setTimeout(() => {
        const input = document.getElementById(id);
        if (input) {
          input.checked = !!value;
        }
      });
    },
    async chooseImage(event) {
      const file = event.target.files?.[0];
      // the same file can be chosen again
      event.target.value = '';
      if (!file) {
        return;
      }
      if (!this.imageTypes.includes(file.type)) {
        this.alertError('imageTypeError');
        return;
      }
      if (file.size > MAX_IMAGE_SIZE_MB * 1024 * 1024) {
        this.alertError('imageSizeError');
        return;
      }
      // sent with the save: an upload serves one save only, which may fail. The image goes to the card it was chosen
      // for, whichever page is shown once it is read
      const pageName = this.pageName;
      try {
        this.changeImage(pageName, file, await this.readImage(file));
      } catch (e) {
        this.alertError('imageReadError');
      }
    },
    changeImage(pageName, file, image) {
      this.changingImage = pageName === this.pageName;
      this.$emit('update-image', {pageName, file, image});
    },
    readImage(file) {
      return new Promise((resolve, reject) => {
        const reader = new FileReader();
        reader.onload = () => resolve(reader.result);
        reader.onerror = () => reject(reader.error);
        reader.readAsDataURL(file);
      });
    },
    alertError(key) {
      document.dispatchEvent(new CustomEvent('alert-message', {detail: {
        alertType: 'error',
        alertMessage: this.$t(`topBar.navigation.settings.card.${key}`, [MAX_IMAGE_SIZE_MB]),
      }}));
    },
  },
};
</script>
