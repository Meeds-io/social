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
    :aria-label="$t('itemLook.layout')"
    class="no-border d-flex ma-0 pa-0">
    <v-btn
      v-for="(layout, index) in layouts"
      :key="layout"
      :aria-pressed="String(layout === value)"
      :disabled="disabled"
      :class="[index && 'ms-2', layout === value ? 'primary-border-color primary--text' : 'border-color']"
      :data-value="layout"
      class="flex-grow-1 flex-shrink-1 text-none py-3"
      height="auto"
      min-width="0"
      width="0"
      outlined
      @click="layout !== value && $emit('input', layout)">
      <span class="d-flex flex-column align-center">
        <v-icon
          :class="layout === value ? 'primary--text' : 'icon-default-color'"
          size="20"
          class="mb-2">
          {{ icons[layout] }}
        </v-icon>
        {{ $t(`itemLook.layout.${layout}`) }}
      </span>
    </v-btn>
  </fieldset>
</template>
<script>
import {LAYOUTS} from '../js/ItemLook.js';

// The layout of a list of items, as tiles
export default {
  props: {
    value: {
      type: String,
      default: null,
    },
    // In their order
    layouts: {
      type: Array,
      default: () => LAYOUTS,
    },
    disabled: {
      type: Boolean,
      default: false,
    },
  },
  data: () => ({
    icons: {
      CARDS: 'fa-th-large',
      COLUMN: 'fa-list',
      ROW: 'fa-ellipsis-h',
    },
  }),
};
</script>
