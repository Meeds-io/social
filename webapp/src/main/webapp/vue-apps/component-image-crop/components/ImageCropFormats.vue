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
  <div class="d-flex flex-column mt-4">
    <div class="d-flex align-center flex-grow-0 pt-1">
      <span class="flex-grow-1">{{ $t('imageCropDrawer.format') }}</span>
      <v-btn
        v-if="useFrame"
        :title="$t('imageCropDrawer.editFrame')"
        :aria-label="$t('imageCropDrawer.editFrame')"
        id="imageCropEditFrameButton"
        icon
        small
        @click="$emit('edit-frame')">
        <v-icon size="16" class="icon-default-color">fas fa-edit</v-icon>
      </v-btn>
    </div>
    <v-card
      :aria-label="$t('imageCropDrawer.format')"
      role="radiogroup"
      class="flex-grow-1 d-flex flex-wrap justify-space-between mt-2 mx-n2 align-self-center"
      width="1000"
      max-width="100%"
      flat>
      <v-card
        v-for="item in formats"
        :id="`imageCropFormat-${item.value}`"
        :key="item.value"
        :outlined="value !== item.value"
        :class="value === item.value && 'primary-border-color'"
        :aria-checked="value === item.value && 'true' || 'false'"
        :aria-label="item.text"
        role="radio"
        min-width="150"
        width="calc(50% - 16px)"
        max-width="200"
        class="image-crop-format-card flex-grow-1 flex-shrink-1 border-box-sizing mx-2 mb-5"
        flat
        @click="$emit('input', item.value)">
        <v-responsive :aspect-ratio="160 / 80" class="fill-height">
          <div class="d-flex flex-column align-center justify-center fill-height">
            <div v-if="item.icon" class="d-flex flex-grow-1 align-center justify-center">
              <v-icon
                :class="item.rotate && 'fa-rotate-90'"
                size="28"
                class="icon-default-color">
                {{ item.icon }}
              </v-icon>
            </div>
            <div v-else class="d-flex flex-column flex-grow-1 align-center justify-center ms-n3">
              <div class="mx-auto mt-auto ps-2 text-subtitle">{{ item.widthLabel }}</div>
              <div class="d-flex mb-auto">
                <div class="my-auto me-2 text-subtitle">{{ item.heightLabel }}</div>
                <v-card
                  :width="item.width"
                  :height="item.height"
                  max-width="100%"
                  color="grey lighten-2"
                  flat />
              </div>
            </div>
            <div>{{ item.text }}</div>
          </div>
        </v-responsive>
      </v-card>
    </v-card>
    <template v-if="isDevice">
      <div>{{ $t('imageCropDrawer.orientation.title') }}</div>
      <v-radio-group
        :value="orientation"
        :aria-label="$t('imageCropDrawer.orientation.title')"
        class="mt-1"
        hide-details
        row
        @change="$emit('orientation', $event)">
        <v-radio
          v-for="item in orientations"
          :id="`imageCropOrientation-${item}`"
          :key="item"
          :value="item"
          :label="$t(`imageCropDrawer.orientation.${item}`)" />
      </v-radio-group>
    </template>
  </div>
</template>
<script>
export default {
  props: {
    value: {
      type: String,
      default: null,
    },
    orientation: {
      type: String,
      default: null,
    },
    formats: {
      type: Array,
      default: () => [],
    },
    useFrame: {
      type: Boolean,
      default: false,
    },
  },
  data: () => ({
    orientations: ['vertical', 'horizontal'],
  }),
  computed: {
    isDevice() {
      return this.$imageFormatUtils.isDeviceFormat(this.value);
    },
  },
  watch: {
    orientation() {
      // A v-radio keeps the native checked state it was rendered with: a screen reader then announces a stale choice
      window.setTimeout(() => {
        this.$el?.querySelectorAll?.('input[type="radio"]')
          .forEach(input => input.checked = input.getAttribute('aria-checked') === 'true');
      });
    },
  },
};
</script>
