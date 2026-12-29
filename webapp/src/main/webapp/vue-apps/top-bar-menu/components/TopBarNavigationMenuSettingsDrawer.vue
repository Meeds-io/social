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
    id="topBarMenuSettingsDrawer"
    ref="drawer"
    v-model="drawer"
    :right="!$vuetify.rtl"
    :loading="saving"
    eager
    @closed="reset">
    <template #title>
      {{ $t('topBar.navigation.settings.title') }}
    </template>
    <template v-if="drawer" #content>
      <div class="pa-4">
        <top-bar-navigation-menu-settings-choice
          id="topBarMenuSelectedItemStyle"
          v-model="settings.selectedItemStyle"
          :title="$t('topBar.navigation.settings.selectedItem')"
          :choices="choices.selectedItemStyle" />
        <div class="text-header mb-2 mt-4">
          {{ $t('topBar.navigation.settings.selectedColor') }}
        </div>
        <color-picker
          id="topBarMenuSelectedItemColor"
          v-model="selectedItemColor"
          :placeholder="primaryColor"
          :restore-label="settings.selectedItemColor && $t('topBar.navigation.settings.restoreColor') || null"
          :aria-label="$t('topBar.navigation.settings.selectedColor')"
          opaque
          @restore="settings.selectedItemColor = null" />
        <top-bar-navigation-menu-settings-choice
          id="topBarMenuSubmenus"
          v-model="settings.submenus"
          :title="$t('topBar.navigation.settings.submenus')"
          :choices="choices.submenus"
          class="mt-4">
          <v-btn
            v-if="settings.submenus === 'COLUMNS'"
            id="topBarMenuColumnsEdit"
            :title="$t('topBar.navigation.settings.columns.edit')"
            :aria-label="$t('topBar.navigation.settings.columns.edit')"
            icon
            @click="$refs.columnsDrawer.open(settings, cardFiles)">
            <v-icon size="18" class="icon-default-color">fa-edit</v-icon>
          </v-btn>
        </top-bar-navigation-menu-settings-choice>
        <top-bar-navigation-menu-settings-choice
          id="topBarMenuOpenSubmenusOn"
          v-model="settings.openSubmenusOn"
          :title="$t('topBar.navigation.settings.openSubmenusOn')"
          :choices="choices.openSubmenusOn"
          class="mt-4" />
        <div
          v-for="name in switches"
          :key="name"
          class="d-flex align-center mt-4">
          <div class="text-header text-start flex-grow-1">{{ $t(`topBar.navigation.settings.${name}`) }}</div>
          <v-switch
            :id="`topBarMenu-${name}`"
            v-model="settings[name]"
            :aria-label="$t(`topBar.navigation.settings.${name}`)"
            class="my-0 ms-auto"
            hide-details
            @change="resyncChecked(`topBarMenu-${name}`, $event)" />
        </div>
        <top-bar-navigation-menu-settings-choice
          id="topBarMenuOnScroll"
          v-model="onScroll"
          :title="$t('topBar.navigation.settings.onScroll')"
          :choices="choices.onScroll"
          class="mt-6" />
        <top-bar-navigation-menu-settings-choice
          id="topBarMenuAtTop"
          v-model="settings.atTop"
          :title="$t('topBar.navigation.settings.atTop')"
          :choices="choices.atTop"
          class="mt-4" />
        <top-bar-navigation-menu-settings-choice
          id="topBarMenuMobile"
          v-model="settings.mobile"
          :title="$t('topBar.navigation.settings.mobile')"
          :choices="choices.mobile"
          class="mt-4" />
      </div>
    </template>
    <template #footer>
      <top-bar-navigation-menu-columns-drawer
        ref="columnsDrawer"
        @apply="applySubmenus" />
      <div class="d-flex align-center">
        <v-btn
          id="topBarMenuSettingsCancel"
          :disabled="saving"
          class="btn ms-auto me-2"
          @click="close">
          {{ $t('topBar.navigation.settings.cancel') }}
        </v-btn>
        <v-btn
          id="topBarMenuSettingsApply"
          :loading="saving"
          color="primary"
          elevation="0"
          @click="save">
          {{ $t('topBar.navigation.settings.apply') }}
        </v-btn>
      </div>
    </template>
  </exo-drawer>
</template>
<script>
import { COLOR_PATTERN } from '../js/PreferenceValues.js';
import { normalizeSettings, toPreferences } from '../js/TopBarMenuSettings.js';

export default {
  data: () => ({
    drawer: false,
    saving: false,
    runningSave: null,
    settings: {},
    // the images chosen since the last save, by the name of the card's page: a file, null to remove the image
    cardFiles: {},
    // The choice in force when no option is stored, which the drawer shows: the bar stays at the top when the site
    // branding makes it sticky or its top banner section has its own sticky option
    currentOnScroll: 'SCROLLS_AWAY',
    switches: ['showIconsInTopBar', 'showIconsInSubmenus', 'showDescriptionsInSubmenus'],
  }),
  computed: {
    choices() {
      return {
        selectedItemStyle: this.choicesOf('selectedItem', ['LINE', 'BACKGROUND', 'TEXT']),
        submenus: this.choicesOf('submenus', ['LIST', 'COLUMNS']),
        openSubmenusOn: this.choicesOf('openSubmenusOn', ['HOVER', 'CLICK']),
        onScroll: this.choicesOf('onScroll', ['SCROLLS_AWAY', 'STAYS_AT_TOP', 'FLOATS']),
        atTop: this.choicesOf('atTop', ['SOLID', 'TRANSPARENT']),
        mobile: this.choicesOf('mobile', ['MENU_BUTTON', 'SCROLLING_TABS']),
      };
    },
    onScroll: {
      get() {
        return this.settings.onScroll || this.currentOnScroll;
      },
      set(value) {
        this.settings.onScroll = value;
      },
    },
    selectedItemColor: {
      get() {
        return this.settings.selectedItemColor || '';
      },
      set(value) {
        this.settings.selectedItemColor = COLOR_PATTERN.test(value || '') ? value : null;
      },
    },
    // The color a selected entry takes while none is set: the site's primary color
    primaryColor() {
      const color = getComputedStyle(document.body).getPropertyValue('--allPagesPrimaryColor')?.trim?.();
      return COLOR_PATTERN.test(color || '') ? color : null;
    },
  },
  created() {
    this.$root.$on('top-bar-menu-settings', this.open);
  },
  beforeDestroy() {
    this.$root.$off('top-bar-menu-settings', this.open);
  },
  methods: {
    async readErrorCode(response) {
      const text = await response.text().catch(() => '');
      try {
        const error = JSON.parse(text);
        return error?.message || error?.detail || '';
      } catch (e) {
        return text;
      }
    },
    choicesOf(option, values) {
      return values.map(value => ({
        value,
        label: this.$t(`topBar.navigation.settings.${option}.${value}`),
      }));
    },
    // The switch's input keeps the checked state it rendered with once clicked: it is set again when the click is over,
    // so a screen reader announces the new state
    resyncChecked(id, value) {
      window.setTimeout(() => {
        const input = document.getElementById(id);
        if (input) {
          input.checked = !!value;
        }
      });
    },
    // Once the running save is over, when the drawer was closed during it: it would show the options that save replaces
    async open() {
      await this.runningSave;
      this.reset();
      this.$refs.drawer.open();
    },
    reset() {
      this.settings = {...this.$root.settings};
      this.cardFiles = {};
      const section = this.$root.$el?.closest?.('.layout-banner-top-section');
      this.currentOnScroll = document.body.classList.contains('topbar-sticky') || section?.classList?.contains?.('layout-sticky-section') ? 'STAYS_AT_TOP' : 'SCROLLS_AWAY';
    },
    applySubmenus({submenuColumns, submenuCards, cardImages, cardFiles}) {
      this.settings = {...this.settings, submenuColumns, submenuCards, cardImages};
      this.cardFiles = cardFiles;
    },
    close() {
      this.$refs.drawer.close();
    },
    // The chosen images, uploaded at each save: a save uses its uploads up, even one that fails. Null when one is not
    // uploaded, nothing being saved then
    async uploadImages(cardFiles) {
      try {
        return Object.fromEntries(await Promise.all(Object.entries(cardFiles).map(async ([pageName, file]) => {
          const uploadId = file ? await this.$uploadService.upload(file) : '';
          if (file && !uploadId) {
            throw new Error('upload refused');
          }
          return [pageName, String(uploadId)];
        })));
      } catch (e) {
        document.dispatchEvent(new CustomEvent('alert-message', {detail: {
          alertType: 'error',
          alertMessage: this.$t('topBar.navigation.settings.card.imageUploadError'),
        }}));
        return null;
      }
    },
    save() {
      this.runningSave = this.store();
    },
    async store() {
      this.saving = true;
      // read before the images are uploaded: closing the drawer meanwhile puts the stored settings back in it
      const preferences = toPreferences(this.settings);
      const cardImages = this.settings.cardImages;
      const images = await this.uploadImages(this.cardFiles);
      if (!images) {
        this.saving = false;
        return;
      }
      const params = new URLSearchParams({
        siteType: this.$root.siteKeyType,
        siteName: this.$root.siteKeyName,
        applicationId: this.$root.portletStorageId,
      }).toString();
      try {
        const response = await fetch(`/layout/rest/sites/application/preferences?${params}`, {
          method: 'PATCH',
          credentials: 'include',
          headers: {
            'Content-Type': 'application/json',
          },
          body: JSON.stringify({
            preferences,
            images,
          }),
        });
        if (!response.ok) {
          throw new Error(await this.readErrorCode(response));
        }
        const stored = {cardImages};
        preferences.forEach(preference => stored[preference.name] = preference.value);
        this.$root.settings = normalizeSettings(stored);
        if (this.drawer) {
          this.close();
        }
      } catch (e) {
        // the server names its refusal with a message code, shown through its label
        const code = e?.message === 'layout busy, retry' ? 'busy' : e?.message;
        document.dispatchEvent(new CustomEvent('alert-message', {detail: {
          alertType: 'error',
          alertMessage: code && this.$te(`topBar.navigation.settings.error.${code}`) ? this.$t(`topBar.navigation.settings.error.${code}`) : this.$t('topBar.navigation.settings.saveError'),
        }}));
      } finally {
        this.saving = false;
      }
    },
  },
};
</script>
