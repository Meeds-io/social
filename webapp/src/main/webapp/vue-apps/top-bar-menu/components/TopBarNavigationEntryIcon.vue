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
  <!-- the page's icon, in the page's own color when it has one; decorative, the entry's label names the page -->
  <v-icon
    v-if="icon"
    :style="iconColor && `color: ${iconColor} !important;` || null"
    class="topbar-menu-entry-icon"
    size="18"
    aria-hidden="true">
    {{ icon }}
  </v-icon>
</template>
<script>
import { COLOR_PATTERN } from '../js/TopBarMenuSettings.js';

const ICON_PATTERN = /^[a-z0-9 -]{1,64}$/;

export default {
  props: {
    navigation: {
      type: Object,
      default: null,
    },
  },
  computed: {
    icon() {
      const icon = this.navigation?.icon;
      return ICON_PATTERN.test(icon || '') ? icon : null;
    },
    iconColor() {
      const color = this.navigation?.iconColor;
      return COLOR_PATTERN.test(color || '') ? color : null;
    },
  },
};
</script>
