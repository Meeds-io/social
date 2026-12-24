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
    <div
      v-if="collapsible"
      :aria-expanded="String(opened)"
      class="d-flex align-center mt-3 mb-5 text-header text-start clickable"
      role="button"
      tabindex="0"
      @click="opened = !opened"
      @keydown.enter.prevent="opened = !opened"
      @keydown.space.prevent="opened = !opened">
      <span>{{ label }}</span>
      <v-spacer />
      <v-icon size="14" class="icon-default-color">{{ opened ? 'fa-chevron-up' : 'fa-chevron-down' }}</v-icon>
    </div>
    <div v-else class="text-header text-start mt-3 mb-5">{{ label }}</div>
    <div v-show="opened">
      <slot></slot>
    </div>
  </div>
</template>
<script>
// A titled group of settings, folded at first when collapsible
export default {
  props: {
    label: {
      type: String,
      default: null,
    },
    collapsible: {
      type: Boolean,
      default: false,
    },
  },
  data() {
    return {
      opened: !this.collapsible,
    };
  },
};
</script>
