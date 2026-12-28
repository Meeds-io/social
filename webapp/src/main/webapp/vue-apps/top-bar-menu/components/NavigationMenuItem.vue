<!--

 This file is part of the Meeds project (https://meeds.io/).

 Copyright (C) 2020 - 2024 Meeds Association contact@meeds.io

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
  <v-menu
    ref="menu"
    v-model="showMenu"
    rounded
    :content-class="`topBar-navigation-drop-menu${$root.settings.configured ? ' white topbar-menu-configured-drop' : ''}${showsColumns ? ' topbar-menu-columns-drop' : ''}`"
    :left="$vuetify.rtl"
    :open-on-hover="isOpenedOnHover && opensOnHover"
    :max-height="menuMaxHeight"
    :close-on-content-click="false"
    bottom
    offset-y
    eager>
    <template #activator="{ on }">
      <v-tab
        ref="tab"
        v-if="hasPage || hasChildren && childrenHasPage"
        :href="navigationNodeUri"
        :target="navigationNodeTarget"
        :rel="navigationNodeRel"
        :link="hasPage"
        :aria-label="navigation.label"
        :class="`mx-auto text-break ${notClickable} ${navigation.tabClass || ''}`"
        :value="navigationNodeUri"
        v-on="on"
        :aria-current="isSelected && 'page' || holdsSelectedEntry && 'true' || null"
        @click="checkLink"
        @keydown="onTabKeydown"
        @change="onTabChange">
        <top-bar-navigation-entry-icon
          v-if="$root.settings.showIconsInTopBar"
          :navigation="navigation"
          class="me-2" />
        <span
          class="text-truncate-3">
          {{ navigation.label }}
        </span>
        <v-icon
          v-if="navigation.target === 'NEW_TAB'"
          size="12"
          aria-hidden="true"
          class="mx-1">
          fa-external-link-alt
        </v-icon>
        <v-btn
          v-if="hasChildren && childrenHasPage"
          ref="chevron"
          icon
          :aria-label="$t('topBar.navigation.menu.openSubMenu', [navigation.label])"
          :aria-hidden="hasPage ? null : 'true'"
          :tabindex="hasPage ? null : -1"
          :aria-expanded="String(!!showMenu)"
          aria-haspopup="menu"
          @click.stop.prevent="openFromChevron"
          @mouseover="opensOnHover && (showMenu = true)">
          <v-icon size="20" aria-hidden="true">
            fa-angle-down
          </v-icon>
        </v-btn>
      </v-tab>
    </template>
    <div
      @keydown="onMenuKeydown"
      @click="onMenuClick">
      <navigation-menu-columns
        v-if="showsColumns"
        :navigation="navigation"
        :base-site-uri="baseSiteUri"
        :parent-navigation-uri="navigation.uri"
        :selected-path="selectedPath"
        @update-navigation-state="updateNavigationState"
        @select="updateNavigationState"
        @leaving-page="leavingPage = true"
        @close-menu="closeFromSubMenu" />
      <navigation-menu-sub-item
        v-for="children in listedChildren"
        class="transparent"
        :key="children.id"
        :navigation="children"
        :base-site-uri="baseSiteUri"
        :parent-navigation-uri="navigation.uri"
        :selected-path="selectedPath"
        :top-bar-entry="isMoreEntry"
        @update-navigation-state="updateNavigationState"
        @select="updateNavigationState"
        @leaving-page="leavingPage = true"
        @close-menu="closeFromSubMenu" />
    </div>
  </v-menu>
</template>

<script>
import tabLinkSemantics from './tabLinkSemantics.js';

export default {
  mixins: [tabLinkSemantics],
  props: {
    navigation: {
      type: Object,
      default: null,
    },
    baseSiteUri: {
      type: String,
      default: null
    },
    selectedPath: {
      type: String,
      default: null
    },
  },
  data () {
    return {
      showMenu: false,
      leavingPage: false,
      isOpenedOnHover: true,
      menuMaxHeight: '100vh'
    };
  },
  computed: {
    // the menus open when the pointer is over their entry, unless the display options open them on a click
    opensOnHover() {
      return this.$root.settings?.openSubmenusOn !== 'CLICK';
    },
    // the entry that holds the pages of the bar that do not fit in it lists them, each one opening its own submenu
    isMoreEntry() {
      return this.navigation?.id === 'topbar-navigation-more';
    },
    showsColumns() {
      return this.$root.settings?.submenus === 'COLUMNS' && !this.isMoreEntry && !!this.hasChildren && this.childrenHasPage;
    },
    listedChildren() {
      return this.showsColumns ? [] : this.navigation?.children;
    },
    isSelected() {
      return this.selectedPath === this.navigationNodeUri;
    },
    // the entry underlined because one of the pages of its menu is the current one is announced as current as well
    holdsSelectedEntry() {
      return !this.isSelected && !!this.navigation?.children?.some?.(child => this.holdsSelectedPath(child));
    },
    menuId() {
      return `topBarNavigationMenu${this._uid}`;
    },
    notClickable() {
      return `${this.hasPage ? ' ' : ' not-clickable ' }`;
    },
    hasChildren() {
      return this.navigation?.children?.length;
    },
    hasPage() {
      return !!this.navigation?.pageKey;
    },
    navigationNodeUri() {
      return this.$navigationUtils.getNavigationNodeUri(this.baseSiteUri, this.navigation);
    },
    navigationNodeTarget() {
      return this.$navigationUtils.getNavigationNodeTarget(this.navigation);
    },
    navigationNodeRel() {
      return this.$navigationUtils.getNavigationNodeRel(this.navigation);
    },
    childrenHasPage() {
      return this.checkChildrenHasPage(this.navigation);
    },
  },
  watch: {
    showMenu() {
      this.isOpenedOnHover = !this.showMenu;
      this.$root.$emit('close-sibling-drop-menus', this); 
    },
    isSelected: {
      immediate: true,
      handler() {
        if (this.isSelected) {
          this.updateNavigationState();
        }
      }
    },
  },
  mounted() {
    this.linkMenu();
  },
  updated() {
    this.linkMenu();
  },
  created() {
    document.addEventListener('click', this.handleCloseMenu);
    window.addEventListener('pageshow', this.onPageShow);
    this.$root.$on('close-sibling-drop-menus', this.handleCloseSiblingMenus);
  },
  beforeDestroy() {
    document.removeEventListener('click', this.handleCloseMenu);
    window.removeEventListener('pageshow', this.onPageShow);
    this.$root.$off('close-sibling-drop-menus', this.handleCloseSiblingMenus);
  },
  methods: {
    updateNavigationState() {
      this.$emit('update-navigation-state', this.navigationNodeUri);
    },
    // The tabs group selects the tab clicked; an entry that only opens a menu is not the current page
    onTabChange() {
      if (this.hasPage) {
        this.updateNavigationState();
      } else {
        this.$emit('restore-navigation-state');
      }
    },
    // The menu only highlights an entry on the arrow keys: the keyboard focus is moved into it
    onTabKeydown(event) {
      if (!this.hasChildren || !this.childrenHasPage) {
        return;
      }
      if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
        event.preventDefault();
        this.openDropMenu(true);
        this.focusMenuEntry(event.key === 'ArrowUp' ? -1 : 0);
      } else if (event.key === ' ' && !this.hasPage) {
        // an entry that only opens a menu is a button: Space opens it as Enter does
        event.preventDefault();
        this.openDropMenu(true);
        this.focusMenuEntry(0);
      }
    },
    holdsSelectedPath(navigation) {
      return this.$navigationUtils.getNavigationNodeUri(this.baseSiteUri, navigation) === this.selectedPath
        || !!navigation.children?.some?.(child => this.holdsSelectedPath(child));
    },
    linkMenu() {
      // the menu content is rendered at the end of the page: its button names it
      const content = this.$refs.menu?.$refs?.content;
      // the element that opens the menu: the entry itself, or its chevron when the entry is a page link
      const opener = this.hasPage ? this.$refs.chevron?.$el : this.$refs.tab?.$el;
      if (content && opener && this.hasChildren && this.childrenHasPage) {
        content.id = this.menuId;
        opener.setAttribute('aria-controls', this.menuId);
      }
    },
    openFromChevron() {
      const opening = !this.showMenu;
      this.openDropMenu(true);
      if (opening) {
        this.focusMenuEntry(0);
      }
    },
    onMenuKeydown(event) {
      const entries = this.menuEntries();
      const index = this.$navigationUtils.entryIndexOf(entries, document.activeElement);
      if (index < 0) {
        return;
      }
      const target = {
        ArrowDown: (index + 1) % entries.length,
        ArrowUp: (index - 1 + entries.length) % entries.length,
        Home: 0,
        End: entries.length - 1,
      }[event.key];
      if (typeof target === 'number') {
        event.preventDefault();
        event.stopPropagation();
        this.focusEntry(entries[target]);
      } else if (event.key === 'Escape' || event.key === 'Tab') {
        // the menu content is rendered apart from the tabs: the focus goes back to what opens it, Tab moving on from there
        if (event.key === 'Escape') {
          // Vuetify's menu would give the focus back to the entry's link on its own Escape handling
          event.preventDefault();
          event.stopPropagation();
        }
        this.showMenu = false;
        this.focusOpener();
      }
    },
    focusOpener() {
      (this.hasPage && this.$refs.chevron?.$el || this.$refs.tab?.$el)?.focus?.();
    },
    // The chosen entry keeps the menu open and the focus while it replaces the page: see NavigationUtils.js
    onMenuClick(event) {
      const entry = event.target?.closest?.('a.v-list-item[href]');
      if (!entry) {
        // an entry that only groups others opens its own sub-menu
        return;
      }
      if (this.$navigationUtils.replacesPage(entry, event)) {
        this.leavingPage = true;
        // Vuetify's list item blurs itself on a click that has a detail
        entry.focus();
        return;
      }
      this.closeFromSubMenu();
    },
    // an entry of a sub-menu that leaves the page in place closes this menu too
    closeFromSubMenu() {
      this.showMenu = false;
      this.focusOpener();
    },
    // The page left with the menu open is shown again by the browser's Back: it shows it closed, the focus on what
    // opens it, the entry that had it being hidden
    onPageShow(event) {
      if (event.persisted && (this.showMenu || this.leavingPage)) {
        this.leavingPage = false;
        this.showMenu = false;
        this.focusOpener();
      }
    },
    // The menu opens on Enter the entry it highlights: it highlights the entry that has the keyboard focus
    focusEntry(entry) {
      this.$navigationUtils.focusMenuEntry(this.$refs.menu, entry);
    },
    menuEntries() {
      return this.$navigationUtils.menuEntries(this.$refs.menu?.$refs?.content);
    },
    focusMenuEntry(index) {
      // once the menu content is displayed
      window.setTimeout(() => {
        const entries = this.menuEntries();
        this.focusEntry(entries[index < 0 ? entries.length - 1 : index]);
      }, 50);
    },
    checkLink(e) {
      if (!this.navigationNodeUri) {
        e.stopPropagation();
        e.preventDefault();
      }
      if (this.navigationNodeUri?.includes?.('#')) {
        if (this.navigationNodeTarget === '_blank') {
          window.open(this.navigationNodeUri);
        } else {
          window.location.href = this.navigationNodeUri;
        }
      } else if (this.hasChildren && this.childrenHasPage) {
        const opening = !this.showMenu;
        this.openDropMenu();
        // however it is opened (Enter, a click, a screen reader's activation), its first entry takes the focus
        if (opening) {
          this.focusMenuEntry(0);
        }
      }
    },
    openDropMenu(persist) {
      if (!persist && this.showMenu) {
        this.showMenu = false;
      } else if (!this.showMenu) {
        this.showMenu = true;
        this.$root.$emit('close-sibling-drop-menus', this);
      }
    },
    handleCloseSiblingMenus(emitter) {
      if (this !== emitter && this.showMenu) {
        this.showMenu = false;
      }
    },
    handleCloseMenu() {
      if (this.leavingPage) {
        // the click on the entry that replaces the page: any later one, the page staying, closes the menu again
        this.leavingPage = false;
        return;
      }
      if (this.showMenu) {
        setTimeout(() => {
          this.showMenu = false;
        }, 100);
      }
    },
    checkChildrenHasPage(navigation) {
      let childrenHasPage = false;
      navigation.children.forEach(child => {
        if (childrenHasPage === true) {
          return;
        }
        if (child.pageKey) {
          childrenHasPage = true;
        } else if (child.children.length > 0) {
          childrenHasPage = this.checkChildrenHasPage(child);
        } else {
          childrenHasPage = false;
        }
      });
      return childrenHasPage;
    },
  }
};
</script>
