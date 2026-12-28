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
  <div>
    <setting-group :label="$t('itemLook.group.look')">
      <setting-option :label="$t('itemLook.style')">
        <setting-choice
          :label="$t('itemLook.style')"
          :value="look.style"
          :options="toOptions('style', styles)"
          :disabled="disabled"
          class="item-look-style"
          @input="update({style: $event})" />
      </setting-option>
      <setting-option
        v-if="cards && look.style === 'FILLED'"
        :label="$t('itemLook.border')"
        :value="look.border"
        :disabled="disabled"
        class="item-look-border"
        @input="update({border: $event})" />
      <template v-if="cards">
        <setting-option :label="$t('itemLook.corners')">
          <setting-choice
            :label="$t('itemLook.corners')"
            :value="corners"
            :options="toOptions('corners', cornerChoices)"
            :disabled="disabled"
            class="item-look-corners"
            @input="updateCorners" />
        </setting-option>
        <component
          :is="cornersInput"
          v-if="cornersInput && corners === 'CUSTOM' && customCornersValue"
          :key="`corners-${version}`"
          :value="customCornersValue"
          :max="maxRadius"
          class="mb-4"
          @refresh="updateCustomCorners" />
      </template>
      <setting-option :label="$t('itemLook.colors')">
        <setting-choice
          :label="$t('itemLook.colors')"
          :value="look.ownColors ? 'OWN' : 'ONE'"
          :options="[{value: 'OWN', label: ownColorsLabel}, {value: 'ONE', label: $t('itemLook.colors.one')}]"
          :disabled="disabled"
          class="item-look-colors"
          @input="update({ownColors: $event === 'OWN'})" />
        <color-picker
          :value="pickerColor"
          :swatches="swatches"
          :placeholder="colorPlaceholder"
          :disabled="disabled"
          :aria-label="$t('itemLook.colors.swatch')"
          resettable
          @input="update({color: $event || null})">
          <template #activator="{on, attrs, color}">
            <v-btn
              :color="color || 'transparent'"
              :disabled="disabled"
              :title="$t('itemLook.colors.swatch')"
              :aria-label="$t('itemLook.colors.swatch')"
              class="item-look-color border-color pa-0 ms-2"
              width="28"
              height="28"
              min-width="28"
              depressed
              v-bind="attrs"
              v-on="on" />
          </template>
        </color-picker>
      </setting-option>
      <!-- Under the row, so that the choice stays where the pointer is when the hint shows -->
      <div
        v-if="look.ownColors && ownColorsHint"
        class="text-subtitle text-start mt-n3 mb-4">
        {{ ownColorsHint }}
      </div>
    </setting-group>
    <setting-group :label="$t('itemLook.group.content')">
      <setting-option :label="$t('itemLook.iconSize')">
        <setting-choice
          :label="$t('itemLook.iconSize')"
          :value="iconSize"
          :options="toOptions('iconSize', iconSizeChoices)"
          :disabled="disabled"
          class="item-look-icon-size"
          @input="updateIconSize" />
      </setting-option>
      <setting-option
        v-if="iconSize === 'CUSTOM'"
        :label="$t('itemLook.customIconSize')"
        class="item-look-custom-icon-size">
        <number-input
          :key="`iconSize-${version}`"
          :value="look.iconSize"
          :min="minIconSize"
          :max="maxIconSize"
          :step="1"
          :icon-size="12"
          :label="$t('itemLook.iconSize')"
          :minus-title="$t('itemLook.decrease', {0: $t('itemLook.iconSize')})"
          :plus-title="$t('itemLook.increase', {0: $t('itemLook.iconSize')})"
          :max-width="108"
          editable
          @input="setIconSize" />
      </setting-option>
      <setting-option :label="$t('itemLook.names')">
        <setting-choice
          :label="$t('itemLook.names')"
          :value="names"
          :options="nameOptions"
          :disabled="disabled"
          class="item-look-names"
          @input="updateNames" />
      </setting-option>
      <setting-option
        v-if="cards && descriptions"
        :label="$t('itemLook.description')"
        :value="look.showDescription"
        :disabled="disabled"
        class="item-look-description"
        @input="update({showDescription: $event})" />
    </setting-group>
    <setting-group v-if="!column || formerColumnHover" :label="$t('itemLook.group.behavior')">
      <setting-option :label="$t('itemLook.hover')">
        <setting-choice
          :label="$t('itemLook.hover')"
          :value="look.hoverEffect"
          :options="toOptions('hover', column ? columnHoverEffects : hoverEffects)"
          :disabled="disabled"
          class="item-look-hover"
          @input="update({hoverEffect: $event})" />
      </setting-option>
      <setting-option v-if="!column" :label="$t('itemLook.alignment')">
        <setting-choice
          :label="$t('itemLook.alignment.horizontal')"
          :value="look.hAlign"
          :options="horizontalOptions"
          :disabled="disabled"
          class="item-look-h-align"
          @input="update({hAlign: $event})" />
        <setting-choice
          v-if="cards"
          :label="$t('itemLook.alignment.vertical')"
          :value="look.vAlign"
          :options="verticalOptions"
          :disabled="disabled"
          class="item-look-v-align ms-2"
          @input="update({vAlign: $event})" />
      </setting-option>
    </setting-group>
  </div>
</template>
<script>
import {CORNERS, HOVER_EFFECTS, ICON_SIZES, MAX_ICON_SIZE, MAX_RADIUS, MIN_ICON_SIZE, STYLES, SUGGESTED_SWATCHES, getCorners, getItemColor, getSkinIconColor, isCircle, isNameBelow, withAlpha} from '../js/ItemLook.js';

// The choices of a look, as ItemLook.js defines it: emits update with the values to change
export default {
  props: {
    look: {
      type: Object,
      default: null,
    },
    // How the items' own colors are called, such as 'Link colors'
    ownColorsLabel: {
      type: String,
      default: null,
    },
    // What the swatch colors when each item takes its own color: the items without one
    ownColorsHint: {
      type: String,
      default: null,
    },
    // Whether a column of items draws Lift, the hover a list saved before the looks keeps
    columnLift: {
      type: Boolean,
      default: false,
    },
    // Whether the items have a description
    descriptions: {
      type: Boolean,
      default: false,
    },
    // Changes whenever the look is replaced rather than edited
    version: {
      type: Number,
      default: 0,
    },
    disabled: {
      type: Boolean,
      default: false,
    },
  },
  data: () => ({
    styles: STYLES,
    swatches: SUGGESTED_SWATCHES,
    hoverEffects: HOVER_EFFECTS,
    columnHoverEffects: ['NONE', 'LIFT'],
    cornerChoices: [...Object.keys(CORNERS), 'CUSTOM'],
    iconSizeChoices: ['OFF', ...Object.keys(ICON_SIZES), 'CUSTOM'],
    minIconSize: MIN_ICON_SIZE,
    maxIconSize: MAX_ICON_SIZE,
    maxRadius: MAX_RADIUS,
    // Picked with the value of another choice, which it starts from
    customCorners: false,
    customIconSize: false,
    // The corners as the radius input edits them
    customCornersValue: null,
    // The radius input of the styling inputs, which only editors need: its module loads when custom corners are picked
    cornersInput: null,
  }),
  computed: {
    cards() {
      return this.look.layout === 'CARDS';
    },
    column() {
      return this.look.layout === 'COLUMN';
    },
    // A column offers no hover, but a list saved before the looks keeps Lift until an editor removes it
    formerColumnHover() {
      return this.columnLift && this.column && this.look.hoverEffect === 'LIFT';
    },
    corners() {
      return !this.customCorners && Object.keys(CORNERS).find(corners => CORNERS[corners] === this.look.radius) || 'CUSTOM';
    },
    iconSize() {
      if (!this.look.showIcon) {
        return 'OFF';
      }
      return !this.customIconSize && Object.keys(ICON_SIZES).find(size => ICON_SIZES[size] === this.look.iconSize) || 'CUSTOM';
    },
    names() {
      if (!this.cards && this.descriptions && this.look.showDescription) {
        return 'DESCRIPTION';
      } else if (!this.look.showName) {
        return 'OFF';
      } else if (!this.cards) {
        return 'ON';
      }
      return isNameBelow(this.look) ? 'BELOW' : 'INSIDE';
    },
    nameOptions() {
      if (this.cards) {
        return this.toOptions('names', ['OFF', 'INSIDE', 'BELOW'])
          .map(option => ({...option, disabled: option.value === 'INSIDE' && isCircle(this.look)}));
      }
      return this.descriptions
        ? [
          {value: 'OFF', label: this.$t('itemLook.names.OFF')},
          {value: 'ON', label: this.$t('itemLook.names.name')},
          {value: 'DESCRIPTION', label: this.$t('itemLook.names.description')},
        ]
        : this.toOptions('names', ['OFF', 'ON']);
    },
    pickerColor() {
      return withAlpha(this.look.color);
    },
    // The color of the items without any
    colorPlaceholder() {
      return withAlpha(getItemColor({defaultColor: getSkinIconColor(this.$root.$el), ...this.look, color: null, ownColors: false}));
    },
    // The start is the left in a left-to-right page, the right in a right-to-left one
    horizontalOptions() {
      const start = this.$vuetify.rtl ? 'right' : 'left';
      const end = this.$vuetify.rtl ? 'left' : 'right';
      return [
        {value: 'START', label: this.$t(`itemLook.alignment.${start}`), icon: `fa-align-${start}`},
        {value: 'CENTER', label: this.$t('itemLook.alignment.center'), icon: 'fa-align-center'},
        {value: 'END', label: this.$t(`itemLook.alignment.${end}`), icon: `fa-align-${end}`},
      ];
    },
    verticalOptions() {
      return [
        {value: 'START', label: this.$t('itemLook.alignment.top'), icon: 'fa-arrow-up'},
        {value: 'CENTER', label: this.$t('itemLook.alignment.middle'), icon: 'fa-arrows-alt-v'},
        {value: 'END', label: this.$t('itemLook.alignment.bottom'), icon: 'fa-arrow-down'},
      ];
    },
  },
  watch: {
    version() {
      this.customCorners = false;
      this.customIconSize = false;
      this.customCornersValue = null;
      this.setCustomCornersValue();
      // A list read with custom corners after a failed load asks for the input again when its options open
      if (this.corners === 'CUSTOM') {
        this.loadCornersInput();
      }
    },
    corners: {
      immediate: true,
      handler(corners) {
        this.setCustomCornersValue();
        if (corners === 'CUSTOM') {
          this.loadCornersInput();
        }
      },
    },
  },
  methods: {
    loadCornersInput() {
      if (this.cornersInput) {
        return;
      }
      window.require(['SHARED/stylingInputs'], () => {
        window.stylingInputsI18n.finally(() => this.cornersInput = Vue.options.components['styling-border-radius-input']);
      }, () => {
        // RequireJS keeps a failed load: without this, custom corners would stay out of reach until a reload
        window.require.undef?.('SHARED/stylingInputs');
      });
    },
    toOptions(setting, values) {
      return values.map(value => ({value, label: this.$t(`itemLook.${setting}.${value}`)}));
    },
    // number-input and color-picker emit while disabled
    update(values) {
      if (!this.disabled) {
        this.$emit('update', values);
      }
    },
    updateCorners(corners) {
      this.customCorners = corners === 'CUSTOM';
      this.update({radius: CORNERS[corners] || this.look.radius});
    },
    setCustomCornersValue() {
      if (this.corners !== 'CUSTOM') {
        this.customCornersValue = null;
      } else if (!this.customCornersValue) {
        const [radiusTopLeft, radiusTopRight, radiusBottomRight, radiusBottomLeft] = getCorners(this.look.radius);
        this.customCornersValue = {radiusTopLeft, radiusTopRight, radiusBottomRight, radiusBottomLeft};
      }
    },
    // Top left first then clockwise, one value when the four are the same
    updateCustomCorners() {
      const value = this.customCornersValue;
      const corners = [value.radiusTopLeft, value.radiusTopRight, value.radiusBottomRight, value.radiusBottomLeft]
        .map(corner => Math.min(MAX_RADIUS, Math.max(0, Math.round(Number(corner) || 0))));
      this.update({radius: corners.every(corner => corner === corners[0]) ? String(corners[0]) : corners.join('-')});
    },
    updateIconSize(size) {
      this.customIconSize = size === 'CUSTOM';
      this.update(size === 'OFF' ? {showIcon: false} : {showIcon: true, ...ICON_SIZES[size] && {iconSize: ICON_SIZES[size]}});
    },
    // number-input emits its value once created, and what is typed, a decimal or no number included
    setIconSize(iconSize) {
      if (iconSize !== this.look.iconSize && Number.isInteger(iconSize) && iconSize >= MIN_ICON_SIZE && iconSize <= MAX_ICON_SIZE) {
        this.update({iconSize});
      }
    },
    updateNames(names) {
      this.update({
        showName: names !== 'OFF',
        ...this.cards && names !== 'OFF' && {namePosition: names},
        ...!this.cards && this.descriptions && {showDescription: names === 'DESCRIPTION'},
      });
    },
  },
};
</script>
