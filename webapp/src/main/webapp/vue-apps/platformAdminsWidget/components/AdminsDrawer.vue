<!--

  This file is part of the Meeds project (https://meeds.io/).

  Copyright (C) 2020 - 2025 Meeds Association contact@meeds.io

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
  <div>
    <exo-drawer
      id="AdminsDrawer"
      ref="drawer"
      v-model="drawer"
      :loading="loading"
      allow-expand
      no-x-scroll
      right
      @expand-updated="expanded = $event">
      <template #title>
        {{ $t('social.admins.drawer.title') }}
      </template>
      <template v-if="drawer" #content>
        <div class="text-body pa-5"> {{ $t('social.admins.drawer.description') }} </div>
        <div
          id="adminsToolbar"
          class="d-flex align-center px-4 pb-2">
          <template v-if="filtering">
            <v-btn
              id="adminsListClearFilterButton"
              :title="$t('social.admins.drawer.clearFilter')"
              :aria-label="$t('social.admins.drawer.clearFilter')"
              class="me-2"
              icon
              @click="clearFilter">
              <v-icon size="16">{{ $vuetify.rtl && 'fa-arrow-right' || 'fa-arrow-left' }}</v-icon>
            </v-btn>
            <v-text-field
              id="adminsListFilterInput"
              ref="filterInput"
              v-model="keyword"
              :placeholder="$t('social.admins.drawer.filter.label')"
              :aria-label="$t('social.admins.drawer.filter.label')"
              class="pa-0 ma-0"
              prepend-inner-icon="fa-filter"
              hide-details
              outlined
              dense />
          </template>
          <template v-else>
            <v-btn
              id="AddAdminButton"
              :title="$t('social.admins.button.add')"
              color="primary"
              elevation="0"
              @click="$root.$emit('admins-add-drawer-open')">
              <v-icon
                color="white"
                class="me-2"
                size="14">
                fa-plus
              </v-icon>
              {{ $t('social.admins.button.add') }}
            </v-btn>
            <v-spacer />
            <v-btn
              id="adminsListFilterButton"
              :title="$t('social.admins.drawer.filter.label')"
              :aria-label="$t('social.admins.drawer.filter.label')"
              icon
              @click="openFilter">
              <v-icon size="18">fa-filter</v-icon>
            </v-btn>
          </template>
        </div>
        <v-list
          v-if="filteredAdmins?.length">
          <admin-card
            v-for="admin in filteredAdmins"
            :key="admin.userName"
            :membership="admin" />
        </v-list>
      </template>
      <template v-if="hasMore" #footer>
        <v-btn
          :loading="loading"
          block
          class="btn pa-0"
          @click="loadNextPage">
          {{ $t('social.admins.drawer.loadMore') }}
        </v-btn>
      </template>
    </exo-drawer>
    <add-admin-drawer />
  </div>
</template>
<script>
export default {
  data: () => ({
    drawer: false,
    expanded: false,
    totalSize: 0,
    admins: [],
    page: 1,
    itemsPerPage: 20,
    hasMore: false,
    filtering: false,
    keyword: null
  }),
  computed: {
    filteredAdmins() {
      const keyword = this.keyword?.trim()?.toLowerCase();
      if (!keyword) {
        return this.admins;
      } else {
        return this.admins.filter(admin => admin.fullName?.toLowerCase().includes(keyword));
      }
    },
  },
  created() {
    this.searchAdmins();
    this.$root.$on('admins-drawer-open', this.open);
    this.$root.$on('platform-settings-admins-refresh', this.searchAdmins);
  },
  beforeDestroy() {
    this.$root.$off('admins-drawer-open', this.open);
    this.$root.$off('platform-settings-admins-refresh', this.searchAdmins);
  },
  methods: {
    // The filter lives in this component, which stays mounted between two
    // openings: each opening starts with the full list
    open() {
      this.filtering = false;
      this.keyword = null;
      this.$refs.drawer.open();
    },
    openFilter() {
      this.filtering = true;
      this.$nextTick(() => this.$refs.filterInput?.focus?.());
    },
    clearFilter() {
      this.filtering = false;
      this.keyword = null;
      this.$nextTick(() => document.getElementById('adminsListFilterButton')?.focus?.());
    },
    close() {
      this.$refs.drawer.close();
    },
    searchAdmins() {
      const offset = (this.page - 1) * this.itemsPerPage;
      this.loading = true;
      return fetch(`${eXo.env.portal.context}/${eXo.env.portal.rest}/v1/groups/memberships?groupId=/platform/administrators&offset=${offset}&limit=${this.itemsPerPage}&returnSize=true`, {
        method: 'GET',
        credentials: 'include',
      }).then(resp => {
        if (!resp || !resp.ok) {
          throw new Error(this.$t('IDMManagement.error.UnknownServerError'));
        } else {
          return resp.json();
        }
      }).then(data => {
        this.admins = data && data.entities || [];
        this.totalSize = data && data.size || 0;
        this.$root.$emit('platform-settings-admins-updated', this.totalSize, this.admins);
        this.hasMore = this.totalSize > this.admins.length;
      })
        .finally(() => this.loading = false);
    },
    loadNextPage() {
      this.page++;
      this.searchAdmins();
    },
  }
};
</script>
