<%@ include file="/init.jsp" %>

<c:choose>
	<c:when test="<%= FragmentPropagationPermission.contains(permissionChecker, themeDisplay.getScopeGroup()) %>">
		<portlet:resourceURL id="<%= SiteFragmentPropagationMVCCommandNames.CANCEL_EXECUTION %>" var="cancelExecutionURL" />
		<portlet:resourceURL id="<%= SiteFragmentPropagationMVCCommandNames.DELETE_EXECUTION %>" var="deleteExecutionURL" />
		<portlet:resourceURL id="<%= SiteFragmentPropagationMVCCommandNames.GET_EXECUTIONS %>" var="getExecutionsURL" />
		<portlet:resourceURL id="<%= SiteFragmentPropagationMVCCommandNames.GET_FRAGMENTS %>" var="getFragmentsURL" />
		<portlet:resourceURL id="<%= SiteFragmentPropagationMVCCommandNames.GET_USAGES %>" var="getUsagesURL" />
		<portlet:resourceURL id="<%= SiteFragmentPropagationMVCCommandNames.LAUNCH_EXECUTION %>" var="launchExecutionURL" />

		<div
			class="site-fragment-propagation"
			data-namespace="<portlet:namespace />"
			data-resource-urls="<%=
				HtmlUtil.escapeAttribute(
					JSONUtil.put(
						"cancel", cancelExecutionURL
					).put(
						"delete", deleteExecutionURL
					).put(
						"executions", getExecutionsURL
					).put(
						"fragments", getFragmentsURL
					).put(
						"launch", launchExecutionURL
					).put(
						"usages", getUsagesURL
					).toString())
			%>"
		>
			<span aria-hidden="true" class="loading-animation"></span>
		</div>

		<%-- The JS is loaded once per page (footer-portlet-javascript); this call initializes the view again after an SPA navigation --%>

		<script>
			if (window.sfpInit) {
				window.sfpInit();
			}
		</script>
	</c:when>
	<c:otherwise>
		<div class="alert alert-warning">
			<liferay-ui:message key="you-do-not-have-permission-to-access-the-requested-resource" />
		</div>
	</c:otherwise>
</c:choose>
