<c:if test='<%= Objects.equals(request.getAttribute("jakarta.servlet.include.servlet_path"), "/view_display_pages.jsp") %>'>
	<style>
		#<portlet:namespace />fm .card-title,
		#<portlet:namespace />fm .card-title .text-truncate,
		#<portlet:namespace />fm .card-title .text-truncate-inline {
			display: block;
			overflow: visible;
			text-overflow: clip;
			white-space: normal;
			word-break: break-word;
		}

		#<portlet:namespace />fm .card-page-item {
			display: flex;
			flex-direction: column;
		}

		#<portlet:namespace />fm .card-page-item *:has(.card),
		#<portlet:namespace />fm .card-page-item .card {
			display: flex;
			flex: 1 1 auto;
			flex-direction: column;
		}

		#<portlet:namespace />fm .card-page-item .card-horizontal .card-row {
			align-items: flex-start;
		}

		#<portlet:namespace />fm .card-page-item .card-horizontal .autofit-col {
			justify-content: flex-start;
		}

		#<portlet:namespace />fm .card-page-item .form-check-middle-left .custom-control-input,
		#<portlet:namespace />fm .card-page-item .form-check-middle-left .custom-control-label {
			top: 32px;
		}
	</style>
</c:if>
