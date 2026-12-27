<!--

  This file is part of the Meeds project (https://meeds.io/).

  Copyright (C) 2020 - 2026 Meeds Association contact@meeds.io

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
  <v-progress-circular
    v-if="loading"
    color="primary"
    size="28"
    indeterminate />
  <number-format
    v-else
    :title="totalSize"
    :value="totalSize"
    use-k-suffix />
</template>
<script>
export default {
  props: {
    group: {
      type: Object,
      default: null
    },
    // The number of members when the list of the groups already gives it
    count: {
      type: Number,
      default: null
    },
  },
  data: () => ({
    totalSize: 0,
    loading: false,
  }),
  watch: {
    group() {
      this.countGroupMembers();
    },
  },
  created() {
    this.countGroupMembers();
  },
  methods: {
    async countGroupMembers() {
      if (this.count !== null) {
        this.totalSize = this.count;
        return;
      }
      try {
        this.loading = true;
        const data =
            await this.$groupMembersService.getGroupMembers(
              this.group?.id,
              null,
              null,
              0,
              1
            ) || {};
        this.totalSize = data?.size || 0;
      } finally {
        this.loading = false;
      }
    },
  }
};
</script>
