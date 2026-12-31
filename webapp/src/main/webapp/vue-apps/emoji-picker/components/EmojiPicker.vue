<!--
 This file is part of the Meeds project (https://meeds.io/).

 Copyright (C) 2025 Meeds Association contact@meeds.io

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
  <v-menu
    v-model="showPicker"
    :close-on-content-click="false"
    :position-x="menuX"
    :position-y="menuY"
    content-class="z-index-modal pickerMenu border-radius overflow-hidden layout-drawer"
    :max-height="maxHeight"
    :max-width="maxWidth"
    absolute
    offset-x
    offset-y>
    <emoji-picker-list
      :emojis="emojis"
      @select-emoji="selectEmoji" />
  </v-menu>
</template>

<script>

export default {
  data() {
    return {
      emojiPickerPosition: {
        top: '40px',
        left: '0px'
      },
      showPicker: false,
      openingRequested: false,
      loadingEmojis: false,
      search: '',
      launcherInstance: null,
      maxHeight: 450,
      maxWidth: 308,
      closeOnEmojiSelect: true,
    };
  },
  created() {
    document.addEventListener('show-emoji-picker', this.showEmojiPicker);
    document.addEventListener('mousedown', this.handleClickOutside);
  },
  beforeDestroy() {
    document.removeEventListener('show-emoji-picker', this.showEmojiPicker);
    document.removeEventListener('mousedown', this.handleClickOutside);
  },
  computed: {
    emojis() {
      return this.$root.emojiBank;
    },
    menuX() {
      return this.emojiPickerPosition?.left;
    },
    menuY() {
      return this.emojiPickerPosition?.top;
    }
  },
  methods: {
    handleClickOutside(event) {
      const launcherEl = this.launcherInstance?.$el;
      const menuEl = document.querySelector('.pickerMenu');
      if (!menuEl?.contains(event.target) && (!launcherEl?.contains(event.target))) {
        this.openingRequested = false;
        this.showPicker = false;
      }
    },
    showEmojiPicker(event) {
      if (this.showPicker) {
        this.showPicker = false;
        return;
      }
      const data = event.detail;
      this.launcherInstance = data.launcherInstance;
      this.closeOnEmojiSelect = data.options?.closeOnEmojiSelect;
      const launcherTop = parseFloat(data.top);
      const launcherLeft = parseFloat(data.left);
      const menuHeight = this.maxHeight;

      const spaceBelow = window.innerHeight - launcherTop;
      const showAbove = spaceBelow < menuHeight;

      this.emojiPickerPosition = {
        top: showAbove ? launcherTop - menuHeight - 45 : launcherTop,
        left: launcherLeft - (this.maxWidth + 32) / 2
      };
      if (this.$root.emojiBank) {
        this.showPicker = true;
      } else {
        this.openOnceEmojisAreLoaded();
      }
    },
    openOnceEmojisAreLoaded() {
      this.openingRequested = true;
      if (this.loadingEmojis) {
        return;
      }
      this.loadingEmojis = true;
      document.dispatchEvent(new CustomEvent('displayTopBarLoading'));
      this.$emojiService.getEmojiBank()
        .then(emojiBank => {
          this.$root.emojiBank = emojiBank;
          if (this.openingRequested) {
            this.showPicker = true;
          }
        })
        .catch(error => {
          console.error(error); // eslint-disable-line no-console
          if (this.openingRequested) {
            document.dispatchEvent(new CustomEvent('alert-message', {detail: {
              alertType: 'error',
              alertMessage: this.$t('emojiPicker.load.error'),
            }}));
          }
        })
        .finally(() => {
          this.openingRequested = false;
          this.loadingEmojis = false;
          document.dispatchEvent(new CustomEvent('hideTopBarLoading'));
        });
    },
    selectEmoji(emoji) {
      this.launcherInstance.$emit('select-emoji', emoji);
      this.$nextTick(() => {
        if (this.closeOnEmojiSelect) {
          this.showPicker = false;
        }
      });
    }
  }
};
</script>
