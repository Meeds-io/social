<%@ page import="org.exoplatform.social.webui.Utils" %>
<%@ page import="io.meeds.social.portlet.WelcomeMessagePortlet" %>
<%@ page import="io.meeds.social.util.JsonUtils" %>
<%@ taglib uri="http://java.sun.com/portlet_2_0" prefix="portlet" %>
<portlet:defineObjects />
<portlet:actionURL var="saveSettingsUrl" />
<portlet:resourceURL var="settingsUrl" />
<%
  String appId = "welcomeMessage" + renderRequest.getWindowID();
  String settings = JsonUtils.toJsonString(WelcomeMessagePortlet.getWindowSettings(renderRequest.getPreferences(), request.getRemoteUser()));
  Object settingName = request.getAttribute("settingName");
  Object firstName = request.getAttribute("firstName");
  Object fullName = request.getAttribute("fullName");
  Object avatarUrl = request.getAttribute("avatarUrl");
  boolean canEdit = Boolean.TRUE.equals(request.getAttribute("canEdit"));
  boolean allowHiding = Boolean.TRUE.equals(request.getAttribute("allowHiding"));
  boolean hidden = Boolean.TRUE.equals(request.getAttribute("hidden"));
%>
<div class="VuetifyApp">
  <div data-app="true"
    class="v-application v-application--is-ltr theme--light"
    id="<%=appId%>">
    <script type="text/javascript">
      require(['PORTLET/social/WelcomeMessage'], app => app.init(<%=Utils.toScriptString(appId)%>, {
        name: <%=settingName == null ? "null" : Utils.toScriptString(settingName)%>,
        settings: JSON.parse(<%=settings == null ? "null" : Utils.toScriptString(settings)%>),
        user: {
          firstName: <%=firstName == null ? "null" : Utils.toScriptString(firstName)%>,
          fullName: <%=fullName == null ? "null" : Utils.toScriptString(fullName)%>,
          avatarUrl: <%=avatarUrl == null ? "null" : Utils.toScriptString(avatarUrl)%>,
        },
        canEdit: <%=canEdit%>,
        allowHiding: <%=allowHiding%>,
        hidden: <%=hidden%>,
        saveSettingsUrl: <%=Utils.toScriptString(saveSettingsUrl)%>,
        settingsUrl: <%=Utils.toScriptString(settingsUrl)%>,
      }));
    </script>
  </div>
</div>
