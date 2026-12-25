<!--

 This file is part of the Meeds project (https://meeds.io/).

 Copyright (C) 2020 - 2024 Meeds Association contact@meeds.io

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
  <!-- Added after third level to make the drawer close animation smooth -->
  <v-navigation-drawer
    ref="secondLevelDrawer"
    v-model="drawer"
    :width="drawerWidth"
    :right="$vuetify.rtl"
    :style="{
      ...drawerOffsetStyle,
      'z-index': zIndex,
    }"
    class="HamburgerMenuSecondLevelParent layout-side-bar border-box-sizing"
    max-width="100%"
    hide-overlay>
    <v-hover v-if="drawer" v-model="$root.hoverSecondLevel">
      <div class="full-width fill-height overflow-x-hidden overflow-y-auto specific-scrollbar">
        <spaces-hamburger-navigation
          v-if="secondLevel === 'spaces'"
          :opened-space="thirdLevelDrawer && openedSpace"
          @close="drawer = false" />
        <space-panel-hamburger-navigation
          v-else-if="secondLevel === 'spaceMenu'"
          :space="openedSpace"
          :home-link="homeLink"
          @close="drawer = false" />
        <site-details
          v-else-if="secondLevel === 'site'"
          :site="site"
          :enable-change-home="$root.allowUserHome"
          :display-sequentially="$root.displaySequentially"
          @close="drawer = false" />
      </div>
    </v-hover>
  </v-navigation-drawer>
</template>
<script>
export default {
  props: {
    value: {
      type: Boolean,
      default: false,
    },
    thirdLevelDrawer: {
      type: Boolean,
      default: false,
    },
    openedSpace: {
      type: Object,
      default: null,
    },
    drawerWidth: {
      type: Number,
      default: null,
    },
    homeLink: {
      type: String,
      default: null,
    },
    secondLevel: {
      type: String,
      default: null,
    },
    site: {
      type: Object,
      default: null,
    },
  },
  data: () => ({
    drawer: false,
    drawerZIndex: 1035,
  }),
  computed: {
    zIndex() {
      // never up to the mask of an active dialog, as ExoDrawer
      return this.drawer ? Math.min(this.drawerZIndex + (eXo.openedDrawers?.length || 0), 1039) : this.drawerZIndex;
    },
    drawerOffset() {
      return this.$root.displaySequentially && this.drawerWidth || 0;
    },
    drawerOffsetStyle() {
      return this.$vuetify.rtl && {right: `${this.drawerOffset}px`} || {left: `${this.drawerOffset}px`};
    },
    expand() {
      return this.$root.expand;
    },
  },
  watch: {
    expand() {
      if (!this.expand) {
        this.$nextTick().then(() => {
          if (!this.expand && this.drawer) {
            this.drawer = false;
          }
        });
      }
    },
    drawer() {
      this.$emit('input', this.drawer);
    },
    value() {
      this.drawer = this.value;
    },
  },
  created() {
    this.drawer = this.value;
  },
};
</script>
