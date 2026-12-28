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
  <li class="topbar-menu-mobile-sub-entry">
    <!-- a group, an entry with no page, shows its title above its pages -->
    <div
      v-if="!hasPage"
      class="topbar-menu-group-title text-subtitle text-uppercase px-4 pt-3 pb-1">
      {{ navigation.label }}
    </div>
    <a
      v-else
      :href="navigationNodeUri"
      :target="$navigationUtils.getNavigationNodeTarget(navigation)"
      :rel="$navigationUtils.getNavigationNodeRel(navigation)"
      :aria-current="navigationNodeUri === selectedPath && 'page' || null"
      class="topbar-menu-mobile-link d-flex align-center text-color ps-7 pe-4 py-2">
      <top-bar-navigation-entry-icon
        v-if="$root.settings.showIconsInSubmenus"
        :navigation="navigation"
        class="me-3" />
      <span>{{ navigation.label }}</span>
    </a>
    <ul
      v-if="hasChildren"
      :class="hasPage && 'ps-3' || 'ps-0'">
      <navigation-mobile-menu-button-entry
        v-for="child in navigation.children"
        :key="child.id"
        :navigation="child"
        :base-site-uri="baseSiteUri"
        :selected-path="selectedPath" />
    </ul>
  </li>
</template>
<script>
export default {
  props: {
    navigation: {
      type: Object,
      default: null,
    },
    baseSiteUri: {
      type: String,
      default: null,
    },
    selectedPath: {
      type: String,
      default: null,
    },
  },
  computed: {
    hasPage() {
      return !!this.navigation?.pageKey;
    },
    hasChildren() {
      return !!this.navigation?.children?.length;
    },
    navigationNodeUri() {
      return this.$navigationUtils.getNavigationNodeUri(this.baseSiteUri, this.navigation);
    },
  },
};
</script>
