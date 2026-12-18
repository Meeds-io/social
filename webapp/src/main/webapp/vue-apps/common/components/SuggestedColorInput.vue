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
    :aria-label="label"
    class="no-border d-flex flex-wrap align-center text-start ma-0 pa-0">
    <v-btn
      :title="$t('itemLook.color.none')"
      :aria-label="$t('itemLook.color.none')"
      :aria-pressed="String(!value)"
      :class="!value && 'border-color-black'"
      class="border-color me-2"
      width="30"
      height="30"
      icon
      @click="$emit('input', null)">
      <v-icon size="14" class="icon-default-color">fa-ban</v-icon>
    </v-btn>
    <v-btn
      v-for="(color, name) in suggestedColors"
      :key="color"
      :title="$t(`itemLook.color.${name}`)"
      :aria-label="$t(`itemLook.color.${name}`)"
      :aria-pressed="String(isSelected(color))"
      :color="color"
      class="me-2"
      width="30"
      height="30"
      min-width="30"
      depressed
      fab
      @click="$emit('input', color)">
      <v-icon
        v-if="isSelected(color)"
        color="white"
        size="14">
        fa-check
      </v-icon>
    </v-btn>
    <color-picker
      :value="pickerColor"
      :label="$t('itemLook.color.custom')"
      class="text-start mt-2"
      swatch-size="30px"
      @input="$emit('input', $event)" />
  </fieldset>
</template>
<script>
import {SUGGESTED_COLORS, withAlpha} from '../js/ItemLook.js';

// The color of an item: none, a suggested one or any other, transparency included
export default {
  props: {
    // #RRGGBB or #RRGGBBAA, null for none
    value: {
      type: String,
      default: null,
    },
    label: {
      type: String,
      default: null,
    },
  },
  data: () => ({
    suggestedColors: SUGGESTED_COLORS,
  }),
  computed: {
    pickerColor() {
      return withAlpha(this.value);
    },
  },
  methods: {
    isSelected(color) {
      return this.pickerColor?.toUpperCase() === `${color}FF`;
    },
  },
};
</script>
