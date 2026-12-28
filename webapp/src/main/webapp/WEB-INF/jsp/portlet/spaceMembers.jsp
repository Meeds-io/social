<%@page import="io.meeds.portal.security.constant.UserRegistrationType"%>
<%@page import="io.meeds.portal.security.service.SecuritySettingService"%>
<%@page import="org.exoplatform.social.core.space.model.Space"%>
<%@page import="org.exoplatform.social.core.space.SpaceUtils"%>
<%@page import="org.exoplatform.container.ExoContainerContext"%>
<%@page import="org.exoplatform.social.core.space.spi.SpaceService"%>
<%@page import="org.exoplatform.commons.utils.CommonsUtils"%>
<%@page import="org.exoplatform.social.webui.Utils"%>
<%
  Object filterPreference = request.getAttribute("filter");
  String filter = filterPreference == null ? "" : ((String[]) filterPreference)[0];
  // A filter is a word: any other stored value is ignored
  if (filter == null || !filter.matches("[A-Za-z]*")) {
    filter = "";
  }

  boolean isManager = false;
  String spaceId = "0";

  Space space = SpaceUtils.getSpaceByContext();
  if (space != null) {
    spaceId = space.getId();
    SpaceService spaceService = ExoContainerContext.getService(SpaceService.class);
    isManager = spaceService.canManageSpace(space, request.getRemoteUser());
  }

  SecuritySettingService securitySettingService = ExoContainerContext.getService(SecuritySettingService.class);
  boolean isExternalFeatureEnabled = securitySettingService.getRegistrationType() == UserRegistrationType.OPEN || securitySettingService.isRegistrationExternalUser();
%>
<div class="VuetifyApp">
  <div data-app="true"
    class="v-application transparent v-application--is-ltr theme--light singlePageApplication"
    id="spaceMembersApplication" flat="">
    <script type="text/javascript">
      require(['PORTLET/social/MembersPortlet'],
          app => app.init(<%=Utils.toScriptString(filter)%>, <%=isManager%>, <%=isExternalFeatureEnabled%>)
      );
    </script>
  </div>
</div>
