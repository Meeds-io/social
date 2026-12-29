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
  <v-app
    :class="[componentId, displayClasses]"
    :role="navigations.length ? 'navigation' : null"
    :aria-label="navigations.length ? $t('topBar.navigation.label.menu') : null"
    class="topBarMenu">
    <v-btn
      v-if="$root.canEdit"
      id="topBarMenuSettingsButton"
      :title="$t('topBar.navigation.settings.open')"
      :aria-label="$t('topBar.navigation.settings.open')"
      class="topbar-menu-settings-button position-absolute z-index-two"
      icon
      @click="$root.$emit('top-bar-menu-settings')">
      <v-icon>fa-cog</v-icon>
    </v-btn>
    <top-bar-navigation-menu-settings-drawer v-if="$root.canEdit" />
    <navigation-mobile-menu-button
      v-if="isMobile && settings.mobile === 'MENU_BUTTON' && navigations.length"
      :navigations="navigations"
      :base-site-uri-of="getNavigationBaseUri"
      :selected-path="selectedPath" />
    <v-footer
      v-else-if="isMobile && mobileNavigations.length"
      ref="mobileFooter"
      :class="isTopBarElement && 'layout-top-bar' || ''"
      class="pa-0 elevation-2"
      inset
      fixed>
      <v-tabs
        class="navigation-mobile-menu"
        v-model="tab"
        color="none"
        optional
        background-color="transparent"
        height="57"
        slider-size="4">
        <navigation-mobile-menu-item
          v-for="(navigation, index) in mobileNavigations"
          :key="navigation.id"
          :navigation="navigation"
          :base-site-uri="getNavigationBaseUri(index)"
          :selected-path="selectedPath"
          @update-navigation-state="updateNavigationState"
          @select-tab="selectTab" />
      </v-tabs>
    </v-footer>
    <v-tabs
      v-else-if="navigations.length"
      v-model="tab"
      ref="tabs"
      class="topbar-navigation-tabs"
      background-color="transparent"
      color="none"
      optional
      height="57"
      slider-size="4">
      <navigation-menu-item
        v-for="(navigation, index) in desktopNavigations"
        ref="navigationItems"
        :key="navigation.id"
        :navigation="navigation"
        :base-site-uri="getNavigationBaseUri(index)"
        :selected-path="selectedPath"
        @update-navigation-state="updateNavigationState"
        @restore-navigation-state="restoreSelectedTab" />
    </v-tabs>
    <!-- Gives the menu its preferred width (max-content) and its smallest one, Home and More (min-content):
         the tabs themselves contribute no width, so the Topbar shrinks the menu before its other applications -->
    <div
      v-if="!isMobile && navigations.length"
      class="topbar-navigation-sizer"
      aria-hidden="true">
      <div
        v-for="(width, index) in sizerWidths"
        :key="index"
        :style="`width: ${width}px`"></div>
    </div>
  </v-app>
</template>
<script>
import { followSectionStyle } from '../js/TopBarSectionStyle.js';

export default {
  data: () => ({
    componentId: `top-bar-menu-${parseInt(Math.random() * 65536)}`,
    initialized: false,
    mounted: false,
    navigations: [],
    mobileNavigations: [],
    scope: 'ALL',
    globalScope: 'children',
    visibility: ['displayed', 'temporal'],
    siteType: eXo.env.portal.siteKeyType?.toUpperCase(),
    siteName: eXo.env.portal.siteKeyType === 'portal'
      || eXo.env.portal.siteKeyName === 'global'
      ? eXo.env.portal.portalName
      : eXo.env.portal.siteKeyName,
    exclude: 'global',
    tab: null,
    measuring: false,
    tabWidths: [],
    moreTabWidth: 0,
    visibleCount: null,
    resizeObserver: null,
  }),
  computed: {
    settings() {
      return this.$root.settings || {};
    },
    // The display options as classes of the menu: none while no option is set, so the menu displays as before
    displayClasses() {
      if (!this.settings.configured) {
        return '';
      }
      return [
        'topbar-menu-configured',
        `topbar-menu-selected-${this.settings.selectedItemStyle.toLowerCase()}`,
        this.settings.showIconsInTopBar && 'topbar-menu-with-icons' || '',
      ].join(' ');
    },
    selectedItemColor() {
      return this.settings.selectedItemColor;
    },
    onScrollClass() {
      return this.settings.onScroll && `topbar-menu-${this.settings.onScroll.toLowerCase().replaceAll('_', '-')}` || null;
    },
    atTopClass() {
      return this.settings.atTop === 'TRANSPARENT' ? 'topbar-menu-transparent' : null;
    },
    isMobile() {
      return this.$vuetify.breakpoint.name === 'sm' || this.$vuetify.breakpoint.name === 'xs' || this.$vuetify.breakpoint.name === 'md';
    },
    smallDevice() {
      return this.$vuetify.breakpoint.name === 'sm' || this.$vuetify.breakpoint.name === 'xs';
    },
    mediumDevice() {
      return this.$vuetify.breakpoint.name === 'md';
    },
    navigationsLength() {
      return this.mobileNavigations?.length || 0;
    },
    loadingFinished() {
      return this.initialized && this.mounted;
    },
    parentScrollableSelector() {
      // The space under the fixed mobile menu goes on the page only when the
      // page scrolls inside its own page body (a .UIPage under the scroller,
      // with no .UIPageBody). A site rendered by its own layout has neither,
      // and its last section (the footer) sits inside the scroller itself.
      return !document.querySelector('.site-scroll-parent .UIPageBody')
        && document.querySelector('.site-scroll-parent .UIPage')
        ? '.site-scroll-parent .UIPage'
        : '.site-scroll-parent';
    },
    siteUri() {
      return this.siteType === 'GROUP' ? `g/${this.siteName?.replaceAll('/', ':')}` : this.siteName;
    },
    selectedPath() {
      const pathname = window.location.pathname;
      if (pathname.toLowerCase() === `${eXo.env.portal.context}/${this.siteUri}/`.toLowerCase()
          || pathname.toLowerCase() === `${eXo.env.portal.context}/${this.siteUri}`.toLowerCase()) {
        return `${eXo.env.portal.context}/${this.siteUri}/${eXo.env.portal.selectedNodeUri}`;
      } else {
        // a page is also displayed at its address followed by a slash, as a space's home is when opened from the side
        // menu (its permanent link redirects there): a page's entry has none, a link's may keep the one it was given
        return pathname.length > 1 && pathname.endsWith('/') && !this.hasEntryAt(pathname) ? pathname.slice(0, -1) : pathname;
      }
    },
    baseSiteUri() {
      return `${eXo.env.portal.context}/${this.siteUri}/`;
    },
    isTopBarElement() {
      return this.$root.isTopBarElement;
    },
    desktopNavigations() {
      if (this.measuring) {
        return this.navigations.length > 1 ? [...this.navigations, this.buildMoreNavigation(this.navigations.slice(1))] : this.navigations;
      } else if (this.visibleCount === null || this.visibleCount >= this.navigations.length) {
        return this.navigations;
      } else {
        return [...this.navigations.slice(0, this.visibleCount), this.buildMoreNavigation(this.navigations.slice(this.visibleCount))];
      }
    },
    preferredWidth() {
      return this.getEntriesWidth(this.tabWidths.length);
    },
    minimalWidth() {
      return this.tabWidths.length > 1 ? Math.min(this.preferredWidth, this.getEntriesWidth(1)) : this.preferredWidth;
    },
    sizerWidths() {
      if (!this.minimalWidth) {
        return [];
      }
      const remainingWidth = this.preferredWidth - this.minimalWidth;
      const piecesCount = Math.ceil(remainingWidth / this.minimalWidth);
      return [this.minimalWidth, ...new Array(piecesCount).fill(remainingWidth / piecesCount)];
    },
  },
  watch: {
    isMobile() {
      if (this.isMobile) {
        this.refreshMobileNavigations();
      } else {
        this.computeSiteBodyMargin();
        void this.measureNavigations();
      }
    },
    smallDevice() {
      if (this.smallDevice) {
        this.refreshMobileNavigations();
      }
    },
    mediumDevice() {
      if (this.mediumDevice) {
        this.refreshMobileNavigations();
      }
    },
    navigationsLength() {
      this.computeSiteBodyMargin();
    },
    onScrollClass() {
      this.applySectionClasses();
    },
    selectedItemColor() {
      this.applySelectedItemColor();
    },
    atTopClass() {
      this.applySectionClasses();
    },
    'settings.mobile': function() {
      this.computeSiteBodyMargin();
    },
    // the icons change the width each entry takes
    'settings.showIconsInTopBar': function() {
      void this.measureNavigations();
    },
    loadingFinished() {
      if (this.loadingFinished) {
        this.$root.$applicationLoaded();
        window.setTimeout(this.hideCachedMenu, 200);
      }
    },
  },
  created() {
    document.addEventListener('space-settings-updated', this.init);
    this.init();
  },
  beforeDestroy() {
    document.removeEventListener('space-settings-updated', this.init);
    document.fonts?.removeEventListener?.('loadingdone', this.measureNavigations);
    this.resizeObserver?.disconnect?.();
    this.stopFollowingSections?.();
  },
  updated() {
    this.removeTablistRole();
  },
  mounted() {
    this.mounted = true;
    // The application is mounted out of the page, which it enters on this event: the bar's section is found from there only
    this.$root.$once('application-mount', this.applySectionClasses);
    this.applySelectedItemColor();
    this.removeTablistRole();
    if (window.ResizeObserver) {
      this.resizeObserver = new ResizeObserver(this.handleResize);
      this.resizeObserver.observe(this.$el);
    }
    // The tabs are measured again each time a web font is loaded: a fallback font gives other widths
    document.fonts?.addEventListener?.('loadingdone', this.measureNavigations);
  },
  methods: {
    // The bars list links to pages: Vuetify gives them role="tablist" at each render
    removeTablistRole() {
      this.$el.querySelectorAll('[role="tablist"]').forEach(bar => bar.removeAttribute('role'));
    },
    init() {
      return this.getNavigations()
        .finally(() => this.initialized = true);
    },
    cacheMenuContent() {
      sessionStorage.setItem(this.$root.cacheId, document.querySelector('#topBarMenu').innerHTML);
    },
    hideCachedMenu() {
      this.refreshWindowSize();
      const menuElements = document.querySelectorAll('.topBarMenu');
      for (const menuElement of menuElements) {
        if (!menuElement.classList.contains(this.componentId)) {
          menuElement.remove();
        }
      }
      window.setTimeout(() => this.cacheMenuContent(), 2000);
    },
    hasEntryAt(path) {
      const isEntryAt = (navigation, baseSiteUri) => this.$navigationUtils.getNavigationNodeUri(baseSiteUri, navigation) === path
        || !!navigation.children?.some?.(child => isEntryAt(child, baseSiteUri));
      return this.navigations.some((navigation, index) => isEntryAt(navigation, this.getNavigationBaseUri(index)));
    },
    getNavigationBaseUri(index) {
      const navigationBaseUri = `${this.baseSiteUri}${this.navigations[0].name}`;
      return index && `${navigationBaseUri}/` || navigationBaseUri;
    },
    async getNavigations() {
      if (this.$root.parentNodeId) {
        const navigations = await this.$navigationService.getNavigations(this.siteName, this.siteType, this.scope, this.visibility, null, this.$root.parentNodeId, null, true, this.$root.pageLanguage);
        this.navigations = navigations || [];
        this.buildNavigations();
      }
    },
    updateNavigationState(value) {
      // The measuring pass creates the More entry over every other entry: its selection is not the menu's
      if (!this.measuring) {
        this.tab = value;
      }
    },
    buildNavigations() {
      if (this.navigations.length && this.navigations[0].children?.length) {
        this.navigations.push(...this.navigations[0].children);
        this.navigations[0].children = [];
      } else {
        this.navigations = [];
      }
      if (this.isMobile) {
        this.refreshMobileNavigations();
      } else {
        void this.measureNavigations();
      }
    },
    buildMoreNavigation(children) {
      return {
        id: 'topbar-navigation-more',
        tabClass: 'topbar-navigation-more',
        name: 'more',
        label: this.$t('topBar.navigation.label.more'),
        withoutIcon: true,
        children,
      };
    },
    getEntriesWidth(count) {
      const entriesWidth = this.tabWidths.slice(0, count).reduce((sum, width) => sum + width, 0);
      return count < this.tabWidths.length ? entriesWidth + this.moreTabWidth : entriesWidth;
    },
    // Renders every entry and the More entry once, to read the width each tab takes with its label
    async measureNavigations() {
      if (this.isMobile || !this.navigations.length || this.measuring || !this.$el.isConnected) {
        return;
      }
      this.measuring = true;
      try {
        await this.$nextTick();
        const tabWidthById = {};
        (this.$refs.navigationItems || []).forEach(item => {
          const tab = this.findTabElement(item);
          tabWidthById[item.navigation.id] = tab ? Math.ceil(tab.getBoundingClientRect().width) : 0;
        });
        this.tabWidths = this.navigations.map(navigation => tabWidthById[navigation.id] || 0);
        this.moreTabWidth = tabWidthById['topbar-navigation-more'] || 0;
      } finally {
        this.measuring = false;
      }
      void this.refreshVisibleCount();
    },
    // A menu item's root element is its v-menu, rendered apart from the tab that activates it
    findTabElement(vm) {
      return this.findTabComponent(vm)?.$el || null;
    },
    findTabComponent(vm) {
      if (vm.$el?.classList?.contains?.('v-tab')) {
        return vm;
      }
      for (const child of vm.$children) {
        const tab = this.findTabComponent(child);
        if (tab) {
          return tab;
        }
      }
      return null;
    },
    // The options of the bar on scroll and at the top of the page apply to the top banner section holding the menu.
    // With none set, the section keeps the site branding's sticky choice and its own sticky option.
    applySectionClasses() {
      const section = this.$el?.closest?.('.layout-banner-top-section');
      if (!section) {
        return;
      }
      [...section.classList].forEach(className => {
        if (className.startsWith('topbar-menu-')) {
          section.classList.remove(className);
        }
      });
      if (this.onScrollClass) {
        section.classList.add(this.onScrollClass);
      }
      if (this.atTopClass) {
        section.classList.add(this.atTopClass);
      }
      this.stopFollowingSections?.();
      this.stopFollowingSections = this.settings.onScroll === 'FLOATS' ? followSectionStyle(section) : null;
      this.refreshSectionHeight();
    },
    // The menus open apart from the bar, at the end of the page: the color is set where both inherit it
    applySelectedItemColor() {
      if (this.selectedItemColor) {
        document.body.style.setProperty('--topbarMenuSelectedColor', this.selectedItemColor);
      } else {
        document.body.style.removeProperty('--topbarMenuSelectedColor');
      }
    },
    // A transparent bar lies over the first section: the section after it starts that much higher
    refreshSectionHeight() {
      const section = this.$el?.closest?.('.layout-banner-top-section');
      if (section && this.atTopClass) {
        section.style.setProperty('--topbarMenuSectionHeight', `${section.offsetHeight}px`);
      } else if (section) {
        section.style.removeProperty('--topbarMenuSectionHeight');
      }
    },
    handleResize() {
      this.refreshSectionHeight();
      // A measure taken before the menu was laid out reads no width at all: measure again once it has one
      if (this.$el.clientWidth && this.navigations.length && !this.tabWidths.some(Boolean)) {
        void this.measureNavigations();
      } else {
        void this.refreshVisibleCount();
      }
    },
    async refreshVisibleCount() {
      if (!this.isMobile && !this.measuring && this.tabWidths.length) {
        // The tabs' own width: the menu's side margins are already left out of it
        this.visibleCount = this.computeVisibleCount(this.$refs.tabs?.$el?.clientWidth || 0);
        await this.$nextTick();
        // The tabs bar recomputes its overflow on a window resize or a change of its items or value, not when only its
        // own width changes, as when the sizer's widths arrive: measured narrower, it would keep scrolling tabs that fit
        this.$refs.tabs?.$refs?.items?.setWidths?.();
        this.refreshSelectedTab();
      }
    },
    // After the tabs group selected an entry that only opens a menu: the selection goes back to the current page's entry
    restoreSelectedTab() {
      this.$nextTick(() => {
        this.tab = null;
        this.refreshSelectedTab();
      });
    },
    // Selects the entry whose page is, or holds, the current page, or More when that entry is one of those it lists
    refreshSelectedTab() {
      const selectedIndex = this.navigations.findIndex((navigation, index) => this.holdsSelectedPath(navigation, this.getNavigationBaseUri(index)));
      if (selectedIndex < 0) {
        return;
      }
      const selectedNavigation = this.desktopNavigations.includes(this.navigations[selectedIndex]) ? this.navigations[selectedIndex] : this.desktopNavigations[this.desktopNavigations.length - 1];
      const selectedItem = (this.$refs.navigationItems || []).find(item => item.navigation === selectedNavigation);
      this.selectTab(selectedItem && this.findTabComponent(selectedItem));
    },
    selectTab(tab) {
      if (tab) {
        // A tab with no link takes as its value its index in the tabs group, in the order the tabs registered
        this.tab = tab.value || tab.tabsBar?.items?.indexOf?.(tab);
      }
    },
    holdsSelectedPath(navigation, baseSiteUri) {
      return this.$navigationUtils.getNavigationNodeUri(baseSiteUri, navigation) === this.selectedPath
        || !!navigation.children?.some?.(child => this.holdsSelectedPath(child, baseSiteUri));
    },
    // Every entry is displayed when they all fit; otherwise as many entries as fit followed by More,
    // and never less than the first entry and More
    computeVisibleCount(availableWidth) {
      const entriesCount = this.tabWidths.length;
      if (entriesCount <= 1 || this.getEntriesWidth(entriesCount) <= availableWidth) {
        return entriesCount;
      }
      let count = entriesCount - 1;
      while (count > 1 && this.getEntriesWidth(count) > availableWidth) {
        count--;
      }
      return count;
    },
    refreshMobileNavigations() {
      if ((this.$vuetify.breakpoint.name === 'md' && this.navigations.length > 3)
          || ((this.$vuetify.breakpoint.name === 'sm' || this.$vuetify.breakpoint.name === 'xs') && this.navigations.length > 2)) {
        this.mobileNavigations = [];
        let children = [];
        if (this.$vuetify.breakpoint.name === 'md') {
          children = this.navigations.slice(2, this.navigations.length);
          this.mobileNavigations.push(...this.navigations.slice(0, 2));
        } else {
          children = this.navigations.slice(1, this.navigations.length);
          this.mobileNavigations.push(...this.navigations.slice(0, 1));
        }
        this.mobileNavigations.push({
          id: 0,
          name: 'more',
          label: this.$t('topBar.navigation.label.more'),
          children: children
        });
      } else {
        this.mobileNavigations = this.navigations;
      }
      this.computeSiteBodyMargin();
    },
    computeSiteBodyMargin() {
      if (this.isMobile && this.navigationsLength > 0 && this.settings.mobile !== 'MENU_BUTTON') {
        window.setTimeout(() => {
          // Exactly the height of the fixed menu, so no strip of page shows between the content and the menu
          const menuHeight = this.$refs.mobileFooter?.$el?.offsetHeight || 57;
          $(this.parentScrollableSelector).css('margin-bottom', `${menuHeight}px`);
        }, 200);
      } else {
        $(this.parentScrollableSelector).css('margin-bottom', '');
      }
    },
    refreshWindowSize() {
      this.$nextTick().then(() => {
        window.setTimeout(() => window.dispatchEvent(new Event('resize')), 200);
      });
    },
  }
};
</script>