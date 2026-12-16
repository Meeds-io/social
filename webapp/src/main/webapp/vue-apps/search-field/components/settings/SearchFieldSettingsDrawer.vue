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
  <exo-drawer
    ref="drawer"
    id="searchFieldSettingsDrawer"
    :loading="saving"
    :right="!$vuetify.rtl">
    <template #title>
      {{ $t('searchField.settings.title') }}
    </template>
    <template v-if="draft" #content>
      <div class="pa-4">
        <v-card
          class="d-flex align-center justify-center tinted-surface-background-color pa-4 mb-4"
          flat>
          <search-field-box
            :placeholder="$root.getPlaceholder(settings, namedSpaces)"
            :filters-title="$root.getFiltersTitle(settings, namedSpaces)"
            preview />
        </v-card>
        <search-field-spaces-option
          :key="`spaces-${version}`"
          :selected.sync="draft.inSpaces"
          :spaces.sync="draft.spaces"
          :hidden-count="draft.hiddenSpaceIds.length"
          @remove-hidden="draft.hiddenSpaceIds = []" />
        <search-field-types-option
          :selected.sync="draft.byTypes"
          :types.sync="draft.types"
          :in-spaces="settings.spaceIds.length > 0" />
        <setting-radios
          :label="$t('searchField.settings.placeholder')"
          :value="draft.customPlaceholder ? 'custom' : 'default'"
          :options="placeholderChoices"
          @input="draft.customPlaceholder = $event === 'custom'" />
        <translation-text-field
          v-if="draft.customPlaceholder"
          id="searchFieldPlaceholder"
          v-model="draft.placeholder"
          :default-language="$root.defaultLanguage"
          :placeholder="$t('searchField.settings.placeholder.hint')"
          :maxlength="255"
          class="mb-4"
          drawer-title="searchField.settings.placeholder.translation"
          no-expand-icon
          back-icon />
        <setting-option
          v-model="draft.showFilterIcon"
          :label="$t('searchField.settings.showFilterIcon')"
          :hint="$t('searchField.settings.showFilterIcon.hint')" />
        <setting-option
          v-model="draft.allowHiding"
          :label="$t('searchField.settings.allowHiding')" />
      </div>
    </template>
    <template #footer>
      <div class="d-flex justify-end">
        <v-btn
          :disabled="saving"
          class="btn me-2"
          @click="close">
          {{ $t('searchField.settings.cancel') }}
        </v-btn>
        <v-btn
          :disabled="!valid"
          :loading="saving"
          class="btn btn-primary"
          @click="save">
          {{ $t('searchField.settings.save') }}
        </v-btn>
      </div>
    </template>
  </exo-drawer>
</template>
<script>
import {getSettings, isSameSettings, saveSettings} from '../../../common/js/PortletSettingsService.js';

export default {
  data: () => ({
    draft: null,
    saving: false,
    // The space picker reads its value only when created: renewed at each opening
    version: 0,
  }),
  computed: {
    placeholderChoices() {
      return ['default', 'custom'].map(value => ({
        value,
        label: this.$t(`searchField.settings.placeholder.${value}`),
      }));
    },
    namedSpaces() {
      return this.draft.inSpaces ? this.draft.spaces.map(({spaceId, displayName}) => ({id: spaceId, displayName})) : [];
    },
    settings() {
      const {inSpaces, spaces, hiddenSpaceIds, byTypes, types, customPlaceholder, placeholder} = this.draft;
      const {showFilterIcon, allowHiding} = this.draft;
      return {
        spaceIds: inSpaces ? [...spaces.map(({spaceId}) => Number(spaceId)), ...hiddenSpaceIds] : [],
        contentTypes: byTypes ? types : [],
        placeholder: customPlaceholder ? placeholder : null,
        showFilterIcon,
        allowHiding,
      };
    },
    // The text in the default language is the one shown when a translation is missing
    valid() {
      return !!this.draft
        && (!this.draft.inSpaces || this.settings.spaceIds.length > 0)
        && (!this.draft.byTypes || this.settings.contentTypes.length > 0)
        && (!this.draft.customPlaceholder || !!this.draft.placeholder?.[this.$root.defaultLanguage]?.trim());
    },
  },
  methods: {
    open() {
      const {settings, spaces} = this.$root;
      const spaceIds = spaces.map(({id}) => Number(id));
      this.draft = {
        inSpaces: settings.spaceIds.length > 0,
        spaces: spaces.map(this.toPickerSpace),
        hiddenSpaceIds: settings.spaceIds.filter(id => !spaceIds.includes(id)),
        byTypes: settings.contentTypes.length > 0,
        types: [...settings.contentTypes],
        customPlaceholder: !!settings.placeholder,
        placeholder: {...settings.placeholder},
        showFilterIcon: settings.showFilterIcon,
        allowHiding: settings.allowHiding,
      };
      this.version++;
      this.$root.loadTypeLabels();
      this.$refs.drawer.open();
    },
    close() {
      this.$refs.drawer.close();
    },
    save() {
      const settings = JSON.parse(JSON.stringify(this.settings));
      this.saving = true;
      return saveSettings(this.$root.saveSettingsUrl, settings)
        .then(() => getSettings(this.$root.settingsUrl))
        .then(stored => {
          this.$root.settings = stored.settings;
          this.$root.spaces = stored.spaces;
          // Users' choices to hide the search are kept by name: a new one has none
          if (stored.name !== this.$root.name) {
            this.$root.name = stored.name;
            this.$root.hidden = false;
          }
          if (!isSameSettings(settings, stored.settings)) {
            throw new Error('The settings of the search field were refused');
          }
          this.$root.$emit('alert-message', this.$t('searchField.settings.saved'), 'success');
          this.close();
        })
        .catch(() => this.$root.$emit('alert-message', this.$t('searchField.settings.saveError'), 'error'))
        .finally(() => this.saving = false);
    },
    toPickerSpace({id, prettyName, displayName}) {
      return {
        id: `space:${prettyName}`,
        remoteId: prettyName,
        spaceId: id,
        providerId: 'space',
        displayName,
        profile: {
          fullName: displayName,
          avatarUrl: `${eXo.env.portal.context}/${eXo.env.portal.rest}/v1/social/spaces/${prettyName}/avatar`,
        },
      };
    },
  },
};
</script>
