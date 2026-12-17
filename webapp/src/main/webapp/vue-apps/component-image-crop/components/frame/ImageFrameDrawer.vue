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
  <exo-drawer
    ref="drawer"
    v-model="drawer"
    id="imageFrameDrawer"
    right
    go-back-button
    disable-pull-to-refresh>
    <template #title>
      {{ $t('imageFrameDrawer.title') }}
    </template>
    <template v-if="drawer" #content>
      <v-form
        ref="form"
        v-model="valid"
        class="pa-4"
        @submit.prevent>
        <v-card
          class="d-flex align-center justify-center pa-4 grey lighten-4"
          flat>
          <image-frame-view
            :format="format"
            :orientation="orientation"
            :frame="frame"
            class="image-frame-drawer-preview">
            <img
              v-if="src"
              :src="src"
              alt=""
              class="d-block full-width">
          </image-frame-view>
        </v-card>
        <template v-if="isDevice">
          <div class="mt-4">{{ $t('imageFrameDrawer.deviceFrameColor') }}</div>
          <v-radio-group
            v-model="frame.frameColor"
            :aria-label="$t('imageFrameDrawer.deviceFrameColor')"
            class="mt-1"
            hide-details
            row>
            <v-radio
              v-for="color in frameColors"
              :id="`imageFrameColor-${color}`"
              :key="color"
              :value="color"
              :label="$t(`imageFrameDrawer.frameColor.${color}`)" />
          </v-radio-group>
        </template>
        <div id="imageFrameBackgroundColor" class="mt-4">
          <color-picker
            v-model="frame.backgroundColor"
            :label="$t('imageFrameDrawer.backgroundColor')"
            resettable />
        </div>
        <div id="imageFrameAccentColor" class="mt-4">
          <color-picker
            v-model="frame.accentColor"
            :label="$t('imageFrameDrawer.accentColor')"
            resettable />
        </div>
        <div class="mt-4">{{ $t('imageFrameDrawer.accentPosition.title') }}</div>
        <v-radio-group
          v-model="frame.accentPosition"
          :aria-label="$t('imageFrameDrawer.accentPosition.title')"
          class="mt-1"
          hide-details>
          <v-radio
            v-for="position in accentPositions"
            :id="`imageFrameAccentPosition-${position}`"
            :key="position"
            :value="position"
            :label="$t(`imageFrameDrawer.accentPosition.${position}`)" />
        </v-radio-group>
        <div class="mt-4">{{ $t('imageFrameDrawer.radius') }}</div>
        <v-text-field
          id="imageFrameRadius"
          :aria-label="$t('imageFrameDrawer.radius')"
          v-model.number="frame.radius"
          :rules="sizeRules"
          :suffix="$t('imageFrameDrawer.px')"
          :min="0"
          :max="maxSize"
          class="image-frame-size-field mt-1 pt-0"
          type="number"
          outlined
          dense />
        <div class="mt-2">{{ $t('imageFrameDrawer.margins') }}</div>
        <div class="d-flex mx-n1 mt-1">
          <div
            v-for="side in sides"
            :key="side.key"
            class="px-1"
            style="width: 25%">
            <div>{{ $t(`imageFrameDrawer.margin.${side.label}`) }}</div>
            <v-text-field
              :id="side.id"
              :aria-label="$t(`imageFrameDrawer.margin.${side.label}`)"
              v-model.number="frame[side.key]"
              :rules="sizeRules"
              :suffix="$t('imageFrameDrawer.px')"
              :min="0"
              :max="maxSize"
              class="mt-1 pt-0"
              type="number"
              outlined
              dense />
          </div>
        </div>
        <div class="text-subtitle">{{ $t('imageFrameDrawer.bottomMarginHint') }}</div>
      </v-form>
    </template>
    <template #footer>
      <div class="d-flex">
        <v-spacer />
        <v-btn
          id="imageFrameDrawerCancel"
          class="btn me-2"
          @click="close">
          {{ $t('imageFrameDrawer.cancel') }}
        </v-btn>
        <v-btn
          :disabled="!valid"
          id="imageFrameDrawerApply"
          class="btn btn-primary"
          @click="apply">
          {{ $t('imageFrameDrawer.apply') }}
        </v-btn>
      </div>
    </template>
  </exo-drawer>
</template>
<script>
const FRAME_KEYS = ['frameColor', 'backgroundColor', 'accentColor', 'accentPosition', 'radius', 'marginTop', 'marginRight', 'marginBottom', 'marginLeft'];

export default {
  data: () => ({
    drawer: false,
    valid: true,
    src: null,
    format: null,
    orientation: null,
    frame: {},
    frameColors: ['light', 'dark'],
    accentPositions: ['bottom-right', 'bottom-left', 'none'],
    sides: [
      {key: 'marginTop', label: 'top', id: 'imageFrameMarginTop'},
      {key: 'marginRight', label: 'right', id: 'imageFrameMarginRight'},
      {key: 'marginBottom', label: 'bottom', id: 'imageFrameMarginBottom'},
      {key: 'marginLeft', label: 'left', id: 'imageFrameMarginLeft'},
    ],
  }),
  computed: {
    isDevice() {
      return this.$imageFormatUtils.isDeviceFormat(this.format);
    },
    maxSize() {
      return this.$imageFormatUtils.MAX_FRAME_SIZE;
    },
    sizeRules() {
      return [
        value => value === '' || (value ?? null) === null
          || (Number.isInteger(value) && value >= 0 && value <= this.maxSize)
          || this.$t('imageFrameDrawer.invalidSize', {0: this.maxSize}),
      ];
    },
  },
  watch: {
    'frame.frameColor'() {
      this.syncNativeChecked();
    },
    'frame.accentPosition'() {
      this.syncNativeChecked();
    },
  },
  methods: {
    // Each opening starts from the frame of the image being edited: the content stays mounted between two openings
    open(frame, src, format, orientation) {
      this.src = src || null;
      this.format = format || null;
      this.orientation = orientation || null;
      const editedFrame = {};
      FRAME_KEYS.forEach(key => editedFrame[key] = frame?.[key] ?? null);
      editedFrame.frameColor = editedFrame.frameColor || this.$imageFormatUtils.DEFAULT_FRAME_COLOR;
      editedFrame.accentPosition = editedFrame.accentPosition || 'none';
      this.frame = editedFrame;
      this.valid = true;
      this.$refs.drawer.open();
    },
    close() {
      this.$refs.drawer.close();
    },
    apply() {
      this.$emit('apply', this.$imageFormatUtils.normalizeFrame(this.frame));
      this.close();
    },
    // A v-radio keeps the native checked state it was rendered with: a screen reader then announces a stale choice
    syncNativeChecked() {
      window.setTimeout(() => {
        this.$el?.querySelectorAll?.('input[type="radio"]')
          .forEach(input => input.checked = input.getAttribute('aria-checked') === 'true');
      });
    },
  },
};
</script>
