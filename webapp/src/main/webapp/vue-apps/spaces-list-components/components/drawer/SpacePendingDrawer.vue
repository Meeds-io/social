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
  <exo-drawer
    id="spacePendingUsersDrawer"
    ref="drawer"
    v-model="drawer"
    :loading="loading"
    :right="!$vuetify.rtl"
    allow-expand
    no-x-scroll>
    <template #title>
      {{ $t('spacesList.pending.drawer.title') }}
    </template>
    <template v-if="drawer" #content>
      <div v-if="memberships?.length" class="pa-5">
        <span class="mb-2">
          {{ $t('spacesList.label.pendingRequests.description') }}
        </span>
        <spaces-role-list
          :memberships="memberships"
          approve-button
          display-date
          @approve="acceptUserRequest"
          @remove="denyUserRequest" />
      </div>
      <div v-else-if="!loading" class="d-flex flex-column align-center justify-center py-8">
        <v-icon size="54" color="secondary">fa-history</v-icon>
        <span class="my-4">{{ $t('spacesList.pending.placeholder.emptyRequests') }}</span>
        <v-btn
          class="btn"
          elevation="0"
          @click="close">
          {{ $t('spacesList.pending.placeholder.close') }}
        </v-btn>
      </div>
    </template>
    <template v-if="hasMore" #footer>
      <div class="d-flex">
        <v-btn
          :loading="loading"
          class="btn me-2"
          block
          @click="loadMore">
          <template>
            {{ $t('spacesList.pending.loadMore') }}
          </template>
        </v-btn>
      </div>
    </template>
  </exo-drawer>
</template>
<script>
export default {
  data: () => ({
    drawer: false,
    loading: false,
    filterType: 'requests',
    pageSize: 0,
    limit: 0,
    memberSpaces: null,
    visitedSpaces: null,
    activeSpaces: null,
    hasMore: false,
    memberships: null,
    requestsRead: 0,
    requestsWanted: 0,
    reading: false,
    outdated: false,
    size: 0,
    lastRead: 0,
    rowsMovedAt: 0,
    pendingUsersCount: 0,
  }),
  watch: {
    filterType() {
      this.reset();
      this.refreshMemberships();
    },
    memberships() {
      this.rowsMovedAt = Date.now();
    },
  },
  created() {
    this.$root.$on('space-list-pending-open', this.open);
  },
  beforeDestroy() {
    this.$root.$off('space-list-pending-open', this.open);
  },
  methods: {
    open(pendingUsersCount, filterType) {
      this.filterType = filterType || 'requests';
      this.pendingUsersCount = pendingUsersCount;
      this.reset();
      this.getSpaceMemberships();
      this.$refs.drawer.open();
    },
    reset() {
      this.pageSize = Math.max(1, parseInt((window.innerHeight - 180) / 56));
      this.requestsRead = 0;
      this.requestsWanted = 0;
      this.outdated = false;
      this.size = 0;
      this.memberships = [];
      this.loading = false;
      this.hasMore = false;
    },
    refreshMemberships() {
      if (this.drawer) {
        this.getSpaceMemberships(true);
      }
    },
    loadMore() {
      this.getSpaceMemberships();
    },
    async getSpaceMemberships(fromStart) {
      // opened again before the answer: only the last read counts
      const read = ++this.lastRead;
      if (!fromStart) {
        this.requestsWanted = this.requestsRead + this.pageSize;
      }
      // the rows shown may pass over somebody until a read from the start succeeds
      this.outdated = this.outdated || !!fromStart;
      const reset = this.outdated;
      // read again, the list keeps what was asked with « Load More » meanwhile
      const count = reset ? Math.max(this.requestsRead, this.requestsWanted, this.pageSize) : this.pageSize;
      this.reading = true;
      this.loading = true;
      try {
        const data = await this.$spaceService.getSpacesByFilter({
          offset: reset ? 0 : this.requestsRead,
          limit: count + 1,
          filter: this.filterType,
        });
        if (read !== this.lastRead) {
          return;
        }
        const requests = data?.spaces || [];
        // a request is one space with one person
        const memberships = requests.slice(0, count)
          .flatMap(space => (space?.pending || []).map(user => ({
            user,
            space,
          })));
        this.memberships = reset ? memberships : [...this.memberships, ...memberships];
        this.requestsRead = (reset ? 0 : this.requestsRead) + Math.min(requests.length, count);
        this.hasMore = requests.length > count;
        this.outdated = false;
      } catch (e) {
        if (read !== this.lastRead) {
          return;
        }
        this.$root.$emit('alert-message', this.$t('spacesList.pending.error.requestsNotRead'), 'error');
        // the button is what reads the list again
        this.hasMore = this.hasMore || this.outdated;
        // an empty panel would say that nobody asks
        if (!this.memberships?.length) {
          this.close();
        }
      } finally {
        if (read === this.lastRead) {
          this.reading = false;
          this.loading = false;
        }
      }
    },
    close() {
      this.$refs.drawer.close();
    },
    isAnswerable(membership) {
      // the second click of a double click must answer neither the same person
      // again, nor the next one, who has just moved under the pointer
      return !membership.answered && Date.now() - this.rowsMovedAt > 500;
    },
    removeAnswered(membership, read, overlapped) {
      if (read === this.lastRead && !overlapped) {
        this.memberships.splice(this.memberships.indexOf(membership), 1);
        // the next ones move up by one
        this.requestsRead--;
        if (!this.memberships.length && this.hasMore) {
          // an empty panel would say that nobody asks
          void this.getSpaceMemberships();
        }
      } else {
        // the list was read during the answer: it may hold the person answered,
        // or have passed over somebody
        void this.getSpaceMemberships(true);
      }
    },
    async acceptUserRequest(membership) {
      if (!this.isAnswerable(membership)) {
        return;
      }
      membership.answered = true;
      const read = this.lastRead;
      const overlapped = this.reading;
      this.loading = true;
      try {
        await this.$spaceService.acceptUserRequest(membership.space.id, membership.user.username);
        this.removeAnswered(membership, read, overlapped);
        this.$root.$emit('alert-message', this.$t('spacesList.pending.userAddedAsSpaceMember'), 'success');
        document.dispatchEvent(new CustomEvent('space-list-pending-updated'));
      } catch (e) {
        membership.answered = false;
        this.$root.$emit('alert-message', this.$t('spacesList.pending.error.unknownErrorWhenSavingRoles'), 'error');
      } finally {
        if (read === this.lastRead && !this.reading) {
          this.loading = false;
        }
      }
    },
    async denyUserRequest(membership) {
      if (!this.isAnswerable(membership)) {
        return;
      }
      membership.answered = true;
      const read = this.lastRead;
      const overlapped = this.reading;
      this.loading = true;
      try {
        await this.$spaceService.refuseUserRequest(membership.space.id, membership.user.username);
        this.removeAnswered(membership, read, overlapped);
        this.$root.$emit('alert-message', this.$t('spacesList.pending.userRequestDenied'), 'success');
        document.dispatchEvent(new CustomEvent('space-list-pending-updated'));
      } catch (e) {
        membership.answered = false;
        this.$root.$emit('alert-message', this.$t('spacesList.pending.error.unknownErrorWhenSavingRoles'), 'error');
      } finally {
        if (read === this.lastRead && !this.reading) {
          this.loading = false;
        }
      }
    },
  }
};
</script>
