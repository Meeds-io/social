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
  <div
    :class="`image-device-frame-${format} image-device-frame-${orientation}`"
    class="image-device-frame position-relative border-box-sizing">
    <div
      :style="bezelStyle"
      class="position-relative border-box-sizing">
      <div
        v-if="format === 'browser'"
        :style="browserBarStyle"
        class="d-flex align-center border-box-sizing">
        <span
          v-for="dot in 3"
          :key="dot"
          :style="browserDotStyle"
          class="rounded-circle flex-shrink-0"></span>
        <span :style="browserAddressStyle" class="flex-grow-1 rounded-pill"></span>
      </div>
      <div
        v-else-if="format === 'phone'"
        :style="speakerStyle"
        class="position-absolute rounded-pill"></div>
      <v-responsive
        :aspect-ratio="screenRatio"
        :style="screenStyle"
        class="image-device-frame-screen overflow-hidden">
        <slot></slot>
      </v-responsive>
    </div>
    <div
      v-if="format === 'laptop'"
      :style="laptopBaseStyle"
      class="mx-auto"></div>
  </div>
</template>
<script>
// Neutral device outlines drawn in CSS, no brand look; sizes in % of the device width so that they scale with the image
const COLORS = {
  light: {
    bezel: '#FFFFFF',
    border: '#C7CED6',
    detail: '#C7CED6',
    screen: '#F2F4F7',
  },
  dark: {
    bezel: '#1F2937',
    border: '#1F2937',
    detail: '#4B5563',
    screen: '#111827',
  },
};

export default {
  props: {
    format: {
      type: String,
      default: null,
    },
    orientation: {
      type: String,
      default: null,
    },
    frameColor: {
      type: String,
      default: null,
    },
  },
  computed: {
    vertical() {
      return this.orientation === 'vertical';
    },
    colors() {
      return COLORS[this.frameColor] || COLORS[this.$imageFormatUtils.DEFAULT_FRAME_COLOR];
    },
    screenRatio() {
      return this.$imageFormatUtils.getDeviceScreenRatio(this.format, this.orientation);
    },
    // Bezel thickness in % of the device width
    bezelSize() {
      switch (this.format) {
      case 'phone':
        return this.vertical ? 5 : 2.5;
      case 'tablet':
        return this.vertical ? 5 : 3.5;
      case 'laptop':
        return 2.5;
      default:
        return 0;
      }
    },
    bezelRadius() {
      switch (this.format) {
      case 'phone':
        return this.vertical ? '14% / 6.5%' : '6.5% / 14%';
      case 'tablet':
        return '4%';
      case 'laptop':
        return '2.5% 2.5% 0 0';
      default:
        return '1%';
      }
    },
    bezelStyle() {
      return {
        padding: `${this.bezelSize}%`,
        backgroundColor: this.colors.bezel,
        border: `1px solid ${this.colors.border}`,
        borderRadius: this.bezelRadius,
        margin: this.format === 'laptop' && '0 6%' || 0,
      };
    },
    screenStyle() {
      return {
        backgroundColor: this.colors.screen,
        borderRadius: this.format === 'phone' && (this.vertical ? '8% / 3.5%' : '3.5% / 8%') || this.format === 'tablet' && '1.5%' || 0,
      };
    },
    speakerStyle() {
      return this.vertical && {
        top: '1.6%',
        left: '40%',
        width: '20%',
        height: '1%',
        backgroundColor: this.colors.detail,
      } || {
        left: '0.8%',
        top: '40%',
        width: '0.6%',
        height: '20%',
        backgroundColor: this.colors.detail,
      };
    },
    browserBarStyle() {
      return {
        padding: '1.5% 2%',
        gap: '1.2%',
        borderBottom: `1px solid ${this.colors.border}`,
      };
    },
    browserDotStyle() {
      return {
        width: '1.6%',
        paddingTop: '1.6%',
        backgroundColor: this.colors.detail,
      };
    },
    browserAddressStyle() {
      return {
        marginInlineStart: '2%',
        paddingTop: '2.2%',
        backgroundColor: this.colors.screen,
      };
    },
    laptopBaseStyle() {
      return {
        width: '100%',
        paddingTop: '2.5%',
        backgroundColor: this.colors.bezel,
        border: `1px solid ${this.colors.border}`,
        borderRadius: '0 0 30% 30% / 0 0 100% 100%',
      };
    },
  },
};
</script>
