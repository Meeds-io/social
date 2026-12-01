<!--

 This file is part of the Meeds project (https://meeds.io/).

 Copyright (C) 2020 - 2026 Meeds Association contact@meeds.io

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
  <div v-if="session" class="themeVersionBar mb-4">
    <div class="text-header mb-2">
      {{ $t('generalSettings.version.label') }}
    </div>
    <div class="themeVersionToggle d-flex">
      <v-btn
        :aria-pressed="String(session.version === 'light')"
        :style="tabStyle('light')"
        class="themeVersionLight flex-grow-1"
        height="40"
        depressed
        tile
        @click="select('light')">
        <v-icon size="16" class="me-2">fa-sun</v-icon>
        <span class="text-none">{{ $t('generalSettings.version.light') }}</span>
      </v-btn>
      <v-btn
        :aria-pressed="String(session.version === 'dark')"
        :style="tabStyle('dark')"
        class="themeVersionDark flex-grow-1"
        height="40"
        depressed
        tile
        @click="select('dark')">
        <v-icon size="16" class="me-2">fa-moon</v-icon>
        <span class="text-none">{{ $t('generalSettings.version.dark') }}</span>
      </v-btn>
    </div>
    <div v-if="session.version === 'dark'" class="themeVersionHelp text-subtitle mt-2">
      {{ $t('generalSettings.version.dark.calculatedHelp') }}
    </div>
    <div v-if="!offered" class="themeVersionNotOffered text-subtitle mt-2">
      <v-icon size="14" class="me-1">fa-info-circle</v-icon>
      {{ $t('generalSettings.version.notOffered') }}
    </div>
  </div>
</template>
<script>
export default {
  inject: {
    session: {
      from: 'themeEditSession',
      default: null,
    },
  },
  computed: {
    // a single mode offered leaves the other version unseen by users
    offered() {
      const modes = this.session?.modesOffered;
      return !modes || modes === 'LIGHT_AND_DARK' || modes === this.session.version.toUpperCase();
    },
  },
  methods: {
    select(version) {
      if (version !== this.session.version) {
        this.$emit('change', version);
      }
    },
    // each tab shows its version whatever the page's display mode, with literals: the dark one on the dark app
    // background (platform-ui displayModes.less --allPagesBaseBackground #1E2328) with the dark body text
    // (--allPagesBaseColorDark #E6E9EB), as the skin has no dark scope to give them inside a light page; the light one
    // on the light app background (#FFFFFF), which a light scope would give too, with the light body text
    // (variables.less @textColorDefault #20282C) and the grey border (@greyColorDefault #E1E8EE), the skin's defaults
    // rather than the active theme's light values a light scope gives for those two (portal BrandingServiceImpl writes
    // them there). The dark one has a border of its own background so that both tabs keep the same width. The selected
    // one is underlined with the secondary colour, the colour of a selected tab, as a border: a depressed v-btn's
    // box-shadow is none !important
    tabStyle(version) {
      const style = version === 'dark' ? {
        backgroundColor: '#1E2328',
        color: '#E6E9EB',
        border: '1px solid #1E2328',
      } : {
        backgroundColor: '#FFFFFF',
        color: '#20282C',
        border: '1px solid #E1E8EE',
      };
      style.flexBasis = 0;
      if (this.session.version === version) {
        style.borderBottom = '3px solid var(--allPagesSecondaryColor, #E25D5D)';
      }
      return style;
    },
  },
};
</script>
