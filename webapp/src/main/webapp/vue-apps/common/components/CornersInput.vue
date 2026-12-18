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
  <fieldset
    :aria-label="$t('itemLook.corners')"
    class="no-border mt-n2 mb-4 mx-0 pa-0">
    <v-radio-group
      :value="different"
      :disabled="disabled"
      class="ma-0 pa-0"
      hide-details
      mandatory
      @change="setDifferent">
      <div class="d-flex align-center justify-space-between">
        <v-radio :value="false" class="ma-0">
          <template #label>
            <span class="text-body">{{ $t('itemLook.corners.same') }}</span>
          </template>
        </v-radio>
        <number-input
          v-if="!different"
          v-bind="inputProps($t('itemLook.corners'))"
          :value="corners[0]"
          @input="setAll" />
      </div>
      <v-radio :value="true" class="ma-0 mt-2">
        <template #label>
          <span class="text-body">{{ $t('itemLook.corners.different') }}</span>
        </template>
      </v-radio>
    </v-radio-group>
    <template v-if="different">
      <div
        v-for="(corner, index) in cornerNames"
        :key="corner"
        class="d-flex align-center justify-space-between ps-8">
        <span class="text-body">{{ $t(`itemLook.corners.${corner}`) }}</span>
        <number-input
          v-bind="inputProps($t(`itemLook.corners.${corner}`))"
          :value="corners[index]"
          @input="setCorner(index, $event)" />
      </div>
    </template>
  </fieldset>
</template>
<script>
import {MAX_RADIUS, getCorners} from '../js/ItemLook.js';

export default {
  props: {
    // One radius in pixels, or the four corners joined by '-', top left first then clockwise
    value: {
      type: String,
      default: '0',
    },
    disabled: {
      type: Boolean,
      default: false,
    },
  },
  data: () => ({
    cornerNames: ['topLeft', 'topRight', 'bottomRight', 'bottomLeft'],
  }),
  computed: {
    different() {
      return this.value.includes('-');
    },
    corners() {
      return getCorners(this.value);
    },
  },
  methods: {
    inputProps(label) {
      return {
        label,
        minusTitle: this.$t('itemLook.decrease', {0: label}),
        plusTitle: this.$t('itemLook.increase', {0: label}),
        max: MAX_RADIUS,
        step: 1,
        iconSize: 12,
        editable: true,
      };
    },
    setDifferent(different) {
      this.$emit('input', different ? this.corners.join('-') : String(this.corners[0]));
      // The browser restores the native state once the click is over, which a screen reader announces
      window.setTimeout(() => this.$el.querySelectorAll('input[type=radio]')
        .forEach(input => input.checked = input.getAttribute('aria-checked') === 'true'));
    },
    setAll(radius) {
      if (this.isValid(radius)) {
        this.$emit('input', String(radius));
      }
    },
    setCorner(index, radius) {
      if (this.isValid(radius)) {
        this.$emit('input', this.corners.map((corner, i) => (i === index ? radius : corner)).join('-'));
      }
    },
    // number-input emits what is typed, a decimal or no number included
    isValid(radius) {
      return !this.disabled && Number.isInteger(radius) && radius >= 0 && radius <= MAX_RADIUS;
    },
  },
};
</script>
