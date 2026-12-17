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
          @input="updateStyle({style: $event})" />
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
        <corners-input
          v-if="corners === 'CUSTOM'"
          :key="`corners-${version}`"
          :value="look.radius"
          :disabled="disabled"
          @input="update({radius: $event})" />
      </template>
      <setting-option :label="$t('itemLook.colors')">
        <setting-choice
          :label="$t('itemLook.colors')"
          :value="look.ownColors ? 'OWN' : 'ONE'"
          :options="[{value: 'OWN', label: ownColorsLabel}, {value: 'ONE', label: $t('itemLook.colors.one')}]"
          :disabled="disabled"
          class="item-look-colors"
          @input="updateStyle({ownColors: $event === 'OWN'})" />
        <color-picker
          :value="pickerColor"
          :placeholder="colorPlaceholder"
          :disabled="disabled"
          :aria-label="$t('itemLook.colors.swatch')"
          resettable
          @input="updateStyle({color: $event || null})">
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
      <number-input
        v-if="iconSize === 'CUSTOM'"
        :key="`iconSize-${version}`"
        :value="look.iconSize"
        :min="minIconSize"
        :max="maxIconSize"
        :step="1"
        :icon-size="12"
        :label="$t('itemLook.iconSize')"
        :minus-title="$t('itemLook.decrease', {0: $t('itemLook.iconSize')})"
        :plus-title="$t('itemLook.increase', {0: $t('itemLook.iconSize')})"
        class="mt-n2 mb-4 ms-n2 justify-start"
        editable
        @input="setIconSize" />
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
    <setting-group v-if="look.layout !== 'COLUMN'" :label="$t('itemLook.group.behavior')">
      <setting-option :label="$t('itemLook.hover')">
        <setting-choice
          :label="$t('itemLook.hover')"
          :value="look.hoverEffect"
          :options="toOptions('hover', hoverEffects)"
          :disabled="disabled"
          class="item-look-hover"
          @input="update({hoverEffect: $event})" />
      </setting-option>
      <setting-option :label="$t('itemLook.alignment')">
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
import {CORNERS, HOVER_EFFECTS, ICON_SIZES, MAX_ICON_SIZE, MIN_ICON_SIZE, STYLES, getSkinPrimaryColor, isCircle, isNameBelow, withAlpha} from '../js/ItemLook.js';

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
    hoverEffects: HOVER_EFFECTS,
    cornerChoices: [...Object.keys(CORNERS), 'CUSTOM'],
    iconSizeChoices: ['OFF', ...Object.keys(ICON_SIZES), 'CUSTOM'],
    minIconSize: MIN_ICON_SIZE,
    maxIconSize: MAX_ICON_SIZE,
    // Picked with the value of another choice, which it starts from
    customCorners: false,
    customIconSize: false,
    primaryColor: null,
  }),
  computed: {
    cards() {
      return this.look.layout === 'CARDS';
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
    // None for the cards made before the looks, which no color fills
    colorPlaceholder() {
      return this.look.compact || this.look.style !== 'FILLED' ? this.primaryColor : null;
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
    },
  },
  created() {
    this.primaryColor = withAlpha(getSkinPrimaryColor());
  },
  methods: {
    toOptions(setting, values) {
      return values.map(value => ({value, label: this.$t(`itemLook.${setting}.${value}`)}));
    },
    // number-input and color-picker emit while disabled
    update(values) {
      if (!this.disabled) {
        this.$emit('update', values);
      }
    },
    // A row or a column made before the looks takes the new colors with its first style or color: its cards keep their size
    updateStyle(values) {
      this.update(this.cards ? values : {...values, compact: true});
    },
    updateCorners(corners) {
      this.customCorners = corners === 'CUSTOM';
      this.update({radius: CORNERS[corners] || this.look.radius});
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
