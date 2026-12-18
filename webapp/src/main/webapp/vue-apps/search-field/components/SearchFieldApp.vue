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
  <v-app v-if="canView">
    <v-card
      :class="buttonsSpacing"
      class="hover-reveal-parent d-flex align-center justify-center border-box-sizing position-relative application-body pa-5"
      min-width="100%"
      max-width="100%"
      flat>
      <search-field-box
        :placeholder="$root.getPlaceholder($root.settings, $root.spaces, $root.limitedToSpaces)"
        :filters-title="$root.getFiltersTitle($root.settings, $root.spaces, $root.limitedToSpaces)"
        :loading="opening"
        @search="openSearch" />
      <div
        v-if="$root.canEdit || canHide"
        :class="$vuetify.rtl ? 'l-0' : 'r-0'"
        class="position-absolute z-index-two t-0 ma-1">
        <v-btn
          v-if="$root.canEdit"
          :title="$t('searchField.settings.edit')"
          :aria-label="$t('searchField.settings.edit')"
          class="hover-reveal"
          small
          icon
          @click="openSettings">
          <v-icon size="18">fa-cog</v-icon>
        </v-btn>
        <hide-application-button
          v-if="canHide"
          :name="$root.name"
          :label="$t('searchField.hide')"
          :error-label="$t('searchField.hideError')"
          type="searchField"
          @hidden="$root.hidden = true" />
      </div>
    </v-card>
    <search-field-settings-drawer
      v-if="settingsDrawer"
      ref="settingsDrawer" />
  </v-app>
</template>
<script>
import {isInLayoutEditor} from '../../common/js/LayoutEditor.js';

export default {
  data: () => ({
    settingsDrawer: false,
    opening: false,
    inLayoutEditor: false,
  }),
  computed: {
    canHide() {
      return this.$root.settings.allowHiding && !!eXo.env.portal.userName;
    },
    // Keeps the field clear of the buttons shown over the card
    buttonsSpacing() {
      const count = [this.$root.canEdit, this.canHide].filter(Boolean).length;
      return count && (count > 1 ? 'pe-16' : 'pe-10');
    },
    // Limited to spaces the user is a member of none of: searching would find everything or nothing
    noAccessibleSpace() {
      return this.$root.limitedToSpaces && !this.$root.spaces.length;
    },
    // A visitor may have no content type to search with
    canSearch() {
      return this.$root.canEdit || (this.$root.connectors.length > 0 && !this.noAccessibleSpace);
    },
    canView() {
      return this.inLayoutEditor || (this.canSearch && !(this.$root.settings.allowHiding && this.$root.hidden));
    },
  },
  watch: {
    canView() {
      this.$root.$updateApplicationVisibility(this.canView);
    },
  },
  mounted() {
    this.inLayoutEditor = isInLayoutEditor(this);
    this.$root.$updateApplicationVisibility(this.canView);
  },
  methods: {
    openSearch(term) {
      if (this.opening) {
        return;
      }
      if (this.noAccessibleSpace) {
        this.$root.$emit('alert-message', this.$t('searchField.noAccessibleSpace'), 'info');
        return;
      }
      const request = {
        term,
        types: this.$root.settings.contentTypes,
        spaceIds: this.$root.spaces.map(({id}) => id),
      };
      this.opening = true;
      window.require(['PORTLET/social/Search'],
        app => app.openSearch(request, this.$root.connectors)
          .catch(this.showError)
          .finally(() => this.opening = false),
        () => {
          // RequireJS keeps a failed load: without this, the next search would wait for it forever
          window.require.undef?.('PORTLET/social/Search');
          this.opening = false;
          this.showError();
        });
    },
    showError() {
      this.$root.$emit('alert-message', this.$t('searchField.searchError'), 'error');
    },
    async openSettings() {
      this.settingsDrawer = true;
      await this.$nextTick();
      this.$refs.settingsDrawer.open();
    },
  },
};
</script>
