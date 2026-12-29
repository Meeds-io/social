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
  <exo-drawer
    id="topBarMenuColumnsDrawer"
    ref="drawer"
    v-model="drawer"
    :right="!$vuetify.rtl"
    :loading="loading"
    go-back-button
    @closed="reset">
    <template #title>
      {{ $t('topBar.navigation.settings.columns.title') }}
    </template>
    <template v-if="drawer" #content>
      <div v-if="pages.length" class="pa-4 text-start">
        <label for="topBarMenuColumnsPage" class="text-header">
          {{ $t('topBar.navigation.settings.columns.submenu') }}
        </label>
        <select
          id="topBarMenuColumnsPage"
          v-model="pageName"
          class="ignore-vuetify-classes width-full text-truncate mt-2 mb-4">
          <option
            v-for="page in pages"
            :key="page.id"
            :value="page.name">
            {{ page.label }}
          </option>
        </select>
        <div class="d-flex align-center mb-2">
          <div class="text-header text-start flex-grow-1">{{ $t('topBar.navigation.settings.columns.groups') }}</div>
          <div class="text-subtitle">{{ $t('topBar.navigation.settings.columns.columns') }}</div>
        </div>
        <div
          v-for="group in groups"
          :id="`topBarMenuColumns-${group.id}`"
          :key="`${pageName}-${group.id}`"
          :aria-label="$t('topBar.navigation.settings.columns.columnsOf', [group.label])"
          role="group"
          class="topbar-menu-columns-group d-flex align-center border-color border-radius px-3 py-2 mb-2">
          <div class="text-body text-start text-truncate flex-grow-1 me-2">{{ group.label }}</div>
          <v-radio-group
            :value="group.columns"
            :disabled="!group.hasPages"
            class="ma-0 pa-0 flex-grow-0 flex-shrink-0"
            hide-details
            row
            @change="setColumns(group, $event)">
            <v-radio
              v-for="count in 2"
              :key="count"
              :value="count"
              :class="count === 2 && 'me-0' || 'me-4'"
              class="my-0 ms-0">
              <template #label>
                <span class="text-body">{{ count }}</span>
              </template>
            </v-radio>
          </v-radio-group>
        </div>
        <top-bar-navigation-menu-card-form
          :page-name="pageName"
          :card="card"
          :image="cardImage"
          class="mt-4"
          @update-card="setCardField"
          @update-image="setCardImage"
          @uploading="uploads += $event ? 1 : -1" />
        <div
          v-if="invalidPage"
          class="text-body error--text mt-4"
          role="alert">
          {{ $t('topBar.navigation.settings.card.invalidUrlOf', [invalidPage.label]) }}
        </div>
      </div>
      <div v-else-if="!loading" class="pa-4 text-body text-start">
        {{ $t(`topBar.navigation.settings.columns.${emptyReason}`) }}
      </div>
    </template>
    <template #footer>
      <div class="d-flex align-center">
        <v-btn
          id="topBarMenuColumnsCancel"
          class="btn ms-auto me-2"
          @click="close">
          {{ $t('topBar.navigation.settings.cancel') }}
        </v-btn>
        <v-btn
          id="topBarMenuColumnsApply"
          :disabled="loading || !pages.length || uploads > 0 || !!invalidPage"
          color="primary"
          elevation="0"
          @click="apply">
          {{ $t('topBar.navigation.settings.apply') }}
        </v-btn>
      </div>
    </template>
  </exo-drawer>
</template>
<script>
import { ownValue } from '../js/PreferenceValues.js';
import { isCardUrl } from '../js/TopBarMenuCards.js';
import { getGroupColumns, getOpenableChildren, setGroupColumns } from '../js/TopBarMenuSettings.js';

export default {
  data: () => ({
    drawer: false,
    loading: false,
    failed: false,
    // the pages of the top bar that have a submenu
    pages: [],
    pageName: null,
    submenuColumns: {},
    submenuCards: {},
    cardImages: {},
    // the images chosen since the last save, by page name: an upload id, empty to remove the image
    cardUploads: {},
    uploads: 0,
  }),
  computed: {
    emptyReason() {
      if (this.failed) {
        return 'loadError';
      }
      // the site is not known: the draft was started before drafts named theirs, or the user may not edit it
      return this.$root.editedSite?.name ? 'noSubmenu' : 'unknownSite';
    },
    card() {
      return ownValue(this.submenuCards, this.pageName) || {};
    },
    cardImage() {
      return ownValue(this.cardImages, this.pageName);
    },
    // a page whose card has an address that would not be accepted, which may not be the page shown
    invalidPage() {
      return this.pages.find(({name}) => {
        const url = ownValue(this.submenuCards, name)?.url;
        return url && !isCardUrl(url);
      });
    },
    groups() {
      const page = this.pages.find(({name}) => name === this.pageName);
      return (page?.children || []).map(group => ({
        id: group.id,
        name: group.name,
        label: group.label,
        // a page that holds no other is alone in its column
        hasPages: !!getOpenableChildren(group).length,
        columns: getGroupColumns(this.submenuColumns, this.pageName, group.name),
      }));
    },
  },
  methods: {
    open(settings, cardUploads) {
      this.reset();
      this.submenuColumns = settings.submenuColumns || {};
      this.submenuCards = settings.submenuCards || {};
      this.cardImages = settings.cardImages || {};
      this.cardUploads = cardUploads || {};
      this.$refs.drawer.open();
      void this.loadPages();
    },
    reset() {
      this.pages = [];
      this.pageName = null;
      this.failed = false;
      this.uploads = 0;
    },
    close() {
      this.$refs.drawer.close();
    },
    // The draft the editor shows has no navigation of its own: the pages are those of the site it is a draft of
    async loadPages() {
      const site = this.$root.editedSite;
      if (!site?.parentNodeId) {
        return;
      }
      this.loading = true;
      try {
        const navigations = await this.$navigationService.getNavigations(site.name, site.type, 'ALL', ['displayed', 'temporal'], null, site.parentNodeId, null, true, this.$root.pageLanguage);
        this.pages = (navigations?.[0]?.children || [])
          .map(page => ({...page, children: getOpenableChildren(page)}))
          .filter(page => page.children.length);
        this.pageName = this.pages[0]?.name || null;
      } catch (e) {
        this.failed = true;
      } finally {
        this.loading = false;
      }
    },
    // The radios' inputs keep the checked state they rendered with once clicked: it is set again when the click is
    // over, so a screen reader announces the new state
    setColumns(group, columns) {
      this.submenuColumns = setGroupColumns(this.submenuColumns, this.pageName, group.name, columns);
      window.setTimeout(() => {
        document.getElementById(`topBarMenuColumns-${group.id}`)?.querySelectorAll('input[type="radio"]')
          .forEach((input, index) => input.checked = index + 1 === columns);
      });
    },
    setCardField({pageName, name, value}) {
      this.submenuCards = {...this.submenuCards, [pageName]: {...ownValue(this.submenuCards, pageName), [name]: value}};
    },
    setCardImage({pageName, uploadId, image}) {
      this.cardUploads = {...this.cardUploads, [pageName]: uploadId};
      this.cardImages = {...this.cardImages, [pageName]: image};
    },
    apply() {
      this.$emit('apply', {
        submenuColumns: this.submenuColumns,
        submenuCards: this.submenuCards,
        cardImages: this.cardImages,
        cardUploads: this.cardUploads,
      });
      this.close();
    },
  },
};
</script>
