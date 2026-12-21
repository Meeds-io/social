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
    :style="containerStyle"
    class="image-frame-view position-relative border-box-sizing full-width">
    <div
      v-if="hasAccent"
      :style="accentStyle"
      class="image-frame-accent position-absolute"></div>
    <div
      :style="frameStyle"
      class="image-frame position-relative overflow-hidden border-box-sizing">
      <image-device-frame
        v-if="isDevice"
        :format="format"
        :orientation="orientation"
        :frame-color="frame && frame.frameColor">
        <slot></slot>
      </image-device-frame>
      <div
        v-else
        :style="imageStyle"
        class="image-frame-image overflow-hidden">
        <slot></slot>
      </div>
    </div>
  </div>
</template>
<script>
// The width at which a size in px is rendered as is: below it, sizes scale down with the image
const REFERENCE_WIDTH = 1280;

// Accent offset behind the frame, in % of the image width, and the part of the frame it covers
const ACCENT_OFFSET = 8;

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
    frame: {
      type: Object,
      default: null,
    },
  },
  data: () => ({
    width: REFERENCE_WIDTH,
    resizeObserver: null,
  }),
  computed: {
    // Sizes are given in px for an image REFERENCE_WIDTH wide: a narrower image scales them down
    scale() {
      return Math.min(1, (this.width || REFERENCE_WIDTH) / REFERENCE_WIDTH);
    },
    isDevice() {
      return this.$imageFormatUtils.isDeviceFormat(this.format);
    },
    radius() {
      return this.frame?.radius || 0;
    },
    margins() {
      return ['marginTop', 'marginRight', 'marginBottom', 'marginLeft'].map(key => this.frame?.[key] || 0);
    },
    hasAccent() {
      return !!this.frame?.accentColor && ['bottom-right', 'bottom-left'].includes(this.frame?.accentPosition);
    },
    accentLeft() {
      return this.frame?.accentPosition === 'bottom-left';
    },
    containerStyle() {
      if (!this.hasAccent) {
        return {};
      }
      return {
        paddingBottom: `${ACCENT_OFFSET}%`,
        [this.accentLeft ? 'paddingLeft' : 'paddingRight']: `${ACCENT_OFFSET}%`,
      };
    },
    accentStyle() {
      return {
        bottom: 0,
        [this.accentLeft ? 'left' : 'right']: 0,
        width: '60%',
        height: '75%',
        backgroundColor: this.frame.accentColor,
        borderRadius: this.scaledRadius(this.radius),
      };
    },
    frameStyle() {
      const [top, right, bottom, left] = this.margins;
      return {
        backgroundColor: this.frame?.backgroundColor || 'transparent',
        borderRadius: this.scaledRadius(this.radius),
        padding: `${this.scaledSize(top)} ${this.scaledSize(right)} ${this.scaledSize(bottom)} ${this.scaledSize(left)}`,
      };
    },
    // A corner of the image is rounded when it is inside the frame: both its sides have a margin.
    // Else it lies on the frame's edge, whose own radius already clips it
    imageStyle() {
      const [top, right, bottom, left] = this.margins;
      const corner = (side1, side2) => side1 && side2 && this.scaledRadius(this.radius) || 0;
      return {
        borderTopLeftRadius: corner(top, left),
        borderTopRightRadius: corner(top, right),
        borderBottomRightRadius: corner(bottom, right),
        borderBottomLeftRadius: corner(bottom, left),
      };
    },
  },
  mounted() {
    this.width = this.$el.clientWidth;
    if (window.ResizeObserver) {
      this.resizeObserver = new window.ResizeObserver(() => this.width = this.$el.clientWidth);
      this.resizeObserver.observe(this.$el);
    }
  },
  beforeDestroy() {
    this.resizeObserver?.disconnect?.();
  },
  methods: {
    // Margins and radius scale by the same factor, measured on the frame's own width
    scaledSize(size) {
      return size && `${(size * this.scale).toFixed(2)}px` || '0';
    },
    scaledRadius(size) {
      return this.scaledSize(size);
    },
  },
};
</script>
