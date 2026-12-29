<!--

 This file is part of the Meeds project (https://meeds.io/).

 Copyright (C) 2026 Meeds Association contact@meeds.io

 This program is free software; you can redistribute it and/or
 modify it under the terms of the GNU Lesser General Public
 License as published by the Free Software Foundation; either
 version 3 of the License, or (at your option) any later version.

 This program is distributed in the hope that it will be useful,
 but WITHOUT ANY WARRANTY; without even the implied warranty of
 MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 Lesser General Public License for more details.

 You should have received a copy of the GNU Lesser General Public License
 along with this program; if not, write to the Free Software Foundation,
 Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.

-->
<template>
  <div
    :style="maxWidth && {maxWidth: `${maxWidth}px`} || null"
    class="topbar-menu-columns d-flex flex-wrap pa-4">
    <div
      v-for="group in groups"
      :key="group.navigation.id"
      :aria-label="group.titled && group.navigation.label || null"
      :class="group.columns === 2 && 'topbar-menu-column-wide'"
      :role="group.titled && 'group' || null"
      class="topbar-menu-column">
      <template v-if="group.titled">
        <navigation-menu-sub-item
          v-if="group.navigation.pageKey"
          :navigation="group.navigation"
          v-bind="entryProps"
          class="topbar-menu-column-title"
          column-title
          v-on="entryListeners" />
        <div
          v-else
          class="topbar-menu-column-title text-font-small-size text-uppercase text-start text-break font-weight-bold px-2 pb-2">
          {{ group.navigation.label }}
        </div>
        <div class="topbar-menu-column-entries pt-2">
          <navigation-menu-sub-item
            v-for="child in group.children"
            :key="child.id"
            :navigation="child"
            v-bind="entryProps"
            class="transparent"
            v-on="entryListeners" />
        </div>
      </template>
      <navigation-menu-sub-item
        v-else
        :navigation="group.navigation"
        v-bind="entryProps"
        class="transparent"
        v-on="entryListeners" />
    </div>
    <navigation-menu-card :navigation="navigation" />
  </div>
</template>
<script>
import { getColumnGroups } from '../js/TopBarMenuSettings.js';

export default {
  props: {
    // the page of the top bar whose submenu is shown
    navigation: {
      type: Object,
      default: null,
    },
    // the room the columns have, in pixels, when they open beside another menu
    maxWidth: {
      type: Number,
      default: null,
    },
    baseSiteUri: {
      type: String,
      default: null,
    },
    parentNavigationUri: {
      type: String,
      default: null,
    },
    selectedPath: {
      type: String,
      default: null,
    },
  },
  computed: {
    groups() {
      return getColumnGroups(this.navigation, this.$root.settings?.submenuColumns);
    },
    entryProps() {
      return {
        baseSiteUri: this.baseSiteUri,
        parentNavigationUri: this.parentNavigationUri,
        selectedPath: this.selectedPath,
      };
    },
    entryListeners() {
      return {
        'update-navigation-state': value => this.$emit('update-navigation-state', value),
        'select': () => this.$emit('select'),
        'leaving-page': () => this.$emit('leaving-page'),
        'close-menu': () => this.$emit('close-menu'),
      };
    },
  },
};
</script>
