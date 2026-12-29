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
  <div class="topbar-menu-mobile-button d-flex justify-end full-width">
    <v-btn
      id="topBarMenuMobileButton"
      :aria-label="$t('topBar.navigation.menu.openMenu')"
      :aria-expanded="String(dialog)"
      aria-controls="topBarMenuMobileDialog"
      icon
      @click="dialog = true">
      <v-icon size="22">fa-bars</v-icon>
    </v-btn>
    <v-dialog
      v-model="dialog"
      content-class="topbar-menu-mobile-dialog white"
      transition="dialog-top-transition"
      fullscreen
      hide-overlay>
      <nav
        id="topBarMenuMobileDialog"
        :aria-label="$t('topBar.navigation.label.menu')"
        data-display-mode="light"
        class="white fill-height">
        <div class="d-flex align-center ps-4 pe-2 py-2">
          <img
            v-if="companyLogo"
            :src="companyLogo"
            class="topbar-menu-mobile-logo me-2"
            alt="">
          <div class="topbar-menu-mobile-company text-body text-start text-truncate font-weight-bold flex-grow-1">{{ companyName }}</div>
          <v-btn
            id="topBarMenuMobileClose"
            :aria-label="$t('topBar.navigation.menu.closeMenu')"
            icon
            @click="dialog = false">
            <v-icon size="20">fa-times</v-icon>
          </v-btn>
        </div>
        <ul class="topbar-menu-mobile-list ps-0 pb-4">
          <li
            v-for="(navigation, index) in navigations"
            :key="navigation.id"
            class="topbar-menu-mobile-entry">
            <div class="d-flex align-center px-4">
              <a
                v-if="navigation.pageKey"
                :href="uriOf(navigation, index)"
                :target="$navigationUtils.getNavigationNodeTarget(navigation)"
                :rel="$navigationUtils.getNavigationNodeRel(navigation)"
                :aria-current="isSelected(navigation, index) && 'page' || null"
                class="topbar-menu-mobile-link d-flex align-center text-color flex-grow-1 py-3 font-weight-bold">
                <top-bar-navigation-entry-icon
                  v-if="$root.settings.showIconsInTopBar"
                  :navigation="navigation"
                  class="me-3" />
                {{ navigation.label }}
              </a>
              <span
                v-else
                class="d-flex align-center text-color flex-grow-1 py-3 font-weight-bold">
                <top-bar-navigation-entry-icon
                  v-if="$root.settings.showIconsInTopBar"
                  :navigation="navigation"
                  class="me-3" />
                {{ navigation.label }}
              </span>
              <v-btn
                v-if="navigation.children && navigation.children.length"
                :aria-label="$t('topBar.navigation.menu.openSubMenu', [navigation.label])"
                :aria-expanded="String(expanded === navigation.id)"
                :aria-controls="`topBarMenuMobileSubMenu${navigation.id}`"
                class="topbar-menu-mobile-expand"
                icon
                @click="toggle(navigation)">
                <v-icon size="18">{{ expanded === navigation.id ? 'fa-angle-up' : 'fa-angle-down' }}</v-icon>
              </v-btn>
            </div>
            <ul
              v-if="expanded === navigation.id"
              :id="`topBarMenuMobileSubMenu${navigation.id}`"
              class="ps-0">
              <navigation-mobile-menu-button-entry
                v-for="child in navigation.children"
                :key="child.id"
                :navigation="child"
                :base-site-uri="baseSiteUriOf(index)"
                :selected-path="selectedPath" />
            </ul>
            <navigation-menu-card
              v-if="expanded === navigation.id"
              :navigation="navigation"
              class="mx-4 mt-2 mb-3"
              full-width
              @choose="closeOnChoice" />
          </li>
        </ul>
      </nav>
    </v-dialog>
  </div>
</template>
<script>
export default {
  props: {
    navigations: {
      type: Array,
      default: () => [],
    },
    baseSiteUriOf: {
      type: Function,
      required: true,
    },
    selectedPath: {
      type: String,
      default: null,
    },
  },
  data: () => ({
    dialog: false,
    expanded: null,
    companyName: eXo.env.portal.companyName,
    // the page gives the text "null" when the platform has no logo
    companyLogo: eXo.env.portal.companyLogo !== 'null' && eXo.env.portal.companyLogo || null,
  }),
  methods: {
    uriOf(navigation, index) {
      return this.$navigationUtils.getNavigationNodeUri(this.baseSiteUriOf(index), navigation);
    },
    isSelected(navigation, index) {
      return this.uriOf(navigation, index) === this.selectedPath;
    },
    // a card can link to a section of the page, or open a tab: the menu, which covers the page, closes unless the link
    // replaces the page
    closeOnChoice(event) {
      if (!this.$navigationUtils.replacesPage(event.target.closest('a'), event)) {
        this.dialog = false;
      }
    },
    toggle(navigation) {
      this.expanded = this.expanded === navigation.id ? null : navigation.id;
    },
  },
};
</script>
