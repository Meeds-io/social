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
  <div
    v-if="card"
    :style="{backgroundColor: background, color: textColor}"
    :class="fullWidth && 'topbar-menu-card-full'"
    class="topbar-menu-card text-start">
    <!-- lazy, and set before its address: the submenus are in the page from its load, closed -->
    <img
      v-if="card.image"
      loading="lazy"
      :src="card.image"
      class="topbar-menu-card-image d-block mb-2"
      alt="">
    <!-- the texts take the card's colors: the size-only classes, the theme's typography ones setting their own -->
    <div
      v-if="card.label"
      :style="{color: labelColor}"
      class="topbar-menu-card-label text-font-small-size text-uppercase text-break font-weight-bold mb-2">
      {{ card.label }}
    </div>
    <div v-if="card.title" class="topbar-menu-card-title text-font-size text-break font-weight-bold mb-2">{{ card.title }}</div>
    <div v-if="card.text" class="topbar-menu-card-text text-font-small-size text-break mb-2">{{ card.text }}</div>
    <!-- an entry of the menu for the arrow keys, and for the click that closes it -->
    <a
      v-if="card.url"
      :href="card.url"
      :target="card.sameTab ? null : '_blank'"
      :rel="card.sameTab ? null : 'noopener noreferrer'"
      class="topbar-menu-card-link v-list-item v-list-item--link text-font-size font-weight-bold"
      @click="$emit('choose', $event)">
      <span class="text-break">{{ card.linkLabel }}</span>
      <v-icon
        :color="textColor"
        class="ms-2"
        size="16"
        aria-hidden="true">
        {{ $vuetify.rtl && 'fa-arrow-left' || 'fa-arrow-right' }}
      </v-icon>
    </a>
  </div>
</template>
<script>
import { COLOR_PATTERN } from '../js/PreferenceValues.js';
import { getSubmenuCard, isReadableOn } from '../js/TopBarMenuCards.js';

const LIGHT_TEXT = '#FFFFFF';
const DARK_TEXT = '#000000';
const LABEL_COLOR = '#FCC90F';

export default {
  props: {
    // the page of the top bar whose submenu ends with the card
    navigation: {
      type: Object,
      default: null,
    },
    fullWidth: {
      type: Boolean,
      default: false,
    },
  },
  computed: {
    card() {
      return this.navigation && getSubmenuCard(this.$root.settings, this.navigation.name, this.$root.pageLanguage);
    },
    // the site's primary color while the card has none
    background() {
      const primaryColor = getComputedStyle(document.body).getPropertyValue('--allPagesPrimaryColor')?.trim?.();
      return this.card?.color || COLOR_PATTERN.test(primaryColor || '') && primaryColor || '#476A9C';
    },
    textColor() {
      return isReadableOn(LIGHT_TEXT, this.background) ? LIGHT_TEXT : DARK_TEXT;
    },
    labelColor() {
      // the design's label, large enough a contrast on the site's color, not on a light one
      return isReadableOn(LABEL_COLOR, this.background, 3) ? LABEL_COLOR : this.textColor;
    },
  },
};
</script>
