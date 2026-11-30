<template>
  <div class="space-search-card">
    <space-card
      :min-width="cardWidth"
      :max-width="cardWidth"
      :height="cardHeight"
      :min-height="cardHeight"
      :space="result"
      :space-action-extensions="spaceActionExtensions"
      display-members-count
      hide-space-description
      class="pa-0"
      @refresh="$emit('refresh')" />
    <search-field-matches
      :field-matches="fieldMatches"
      :style="`max-width: ${cardWidth}px;`"
      class="px-2" />
  </div>
</template>
<script>
export default {
  props: {
    term: {
      type: String,
      default: null,
    },
    result: {
      type: Object,
      default: null,
    },
  },
  data: () => ({
    spaceActionExtensions: [],
    cardWidth: 400,
    cardHeight: 130,
  }),
  computed: {
    isMobile() {
      return this.$vuetify.breakpoint.smAndDown;
    },
    fieldMatches() {
      return this.result?.fieldMatches || null;
    },
  },
  created() {
    document.addEventListener('extension-profile-extension-action-updated', this.refreshExtensions);
    this.refreshExtensions();
    this.$root.$on('spaces-list-refresh', this.emitRefresh);
    // the search drawer serves no additional skin module: the card's skin is loaded here
    this.$utils.importSkin('portal', 'SpaceCard').catch(() => null);
  },
  beforeDestroy() {
    document.removeEventListener('extension-profile-extension-action-updated', this.refreshExtensions);
    this.$root.$off('spaces-list-refresh', this.emitRefresh);
  },
  methods: {
    refreshExtensions() {
      this.spaceActionExtensions = extensionRegistry.loadExtensions('profile-extension', 'action') || [];
    },
    emitRefresh() {
      this.$emit('refresh');
    }
  }
};
</script>
