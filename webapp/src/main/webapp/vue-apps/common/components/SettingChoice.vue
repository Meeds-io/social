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
    class="v-item-group v-btn-toggle v-btn-toggle--dense theme--light no-border ma-0 pa-0">
    <v-btn
      v-for="option in options"
      :key="option.value"
      :input-value="option.value === value"
      :disabled="disabled || option.disabled"
      :title="option.icon && option.label"
      :aria-label="option.icon && option.label"
      :aria-pressed="String(option.value === value)"
      :class="option.value === value && 'primary--text'"
      :data-value="option.value"
      class="px-2 text-none text-font-size"
      height="32"
      min-width="32"
      small
      @click="option.value !== value && $emit('input', option.value)">
      <v-icon
        v-if="option.icon"
        :class="option.value === value ? 'primary--text' : 'icon-default-color'"
        size="14">
        {{ option.icon }}
      </v-icon>
      <template v-else>{{ option.label }}</template>
    </v-btn>
  </fieldset>
</template>
<script>
// One choice among a few, as joined buttons
export default {
  props: {
    // Its accessible name
    label: {
      type: String,
      default: null,
    },
    value: {
      type: String,
      default: null,
    },
    // [{value, label, icon, disabled}]: an option with an icon shows it instead of its label
    options: {
      type: Array,
      default: () => [],
    },
    disabled: {
      type: Boolean,
      default: false,
    },
  },
};
</script>
