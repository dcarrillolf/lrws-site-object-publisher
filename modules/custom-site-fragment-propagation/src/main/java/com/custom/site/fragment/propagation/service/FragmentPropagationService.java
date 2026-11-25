package com.custom.site.fragment.propagation.service;

import com.custom.site.fragment.propagation.background.task.FragmentPropagationBackgroundTaskExecutor;

import com.liferay.fragment.configuration.FragmentServiceConfiguration;
import com.liferay.fragment.constants.FragmentConstants;
import com.liferay.fragment.model.FragmentCollection;
import com.liferay.fragment.model.FragmentEntry;
import com.liferay.fragment.model.FragmentEntryLink;
import com.liferay.fragment.service.FragmentCollectionLocalService;
import com.liferay.fragment.service.FragmentEntryLinkLocalService;
import com.liferay.fragment.service.FragmentEntryLocalService;
import com.liferay.portal.configuration.module.configuration.ConfigurationProvider;
import com.liferay.portal.kernel.backgroundtask.BackgroundTask;
import com.liferay.portal.kernel.backgroundtask.BackgroundTaskManager;
import com.liferay.portal.kernel.backgroundtask.BackgroundTaskResult;
import com.liferay.portal.kernel.backgroundtask.constants.BackgroundTaskConstants;
import com.liferay.portal.kernel.dao.orm.ActionableDynamicQuery;
import com.liferay.portal.kernel.dao.orm.DynamicQuery;
import com.liferay.portal.kernel.dao.orm.OrderFactoryUtil;
import com.liferay.portal.kernel.dao.orm.ProjectionFactoryUtil;
import com.liferay.portal.kernel.dao.orm.RestrictionsFactoryUtil;
import com.liferay.portal.kernel.exception.PortalException;
import com.liferay.portal.kernel.json.JSONArray;
import com.liferay.portal.kernel.json.JSONFactory;
import com.liferay.portal.kernel.json.JSONObject;
import com.liferay.portal.kernel.log.Log;
import com.liferay.portal.kernel.log.LogFactoryUtil;
import com.liferay.portal.kernel.model.Group;
import com.liferay.portal.kernel.model.Layout;
import com.liferay.portal.kernel.model.User;
import com.liferay.portal.kernel.service.GroupLocalService;
import com.liferay.portal.kernel.service.LayoutLocalService;
import com.liferay.portal.kernel.service.ServiceContext;
import com.liferay.portal.kernel.service.ServiceContextThreadLocal;
import com.liferay.portal.kernel.service.UserLocalService;
import com.liferay.portal.kernel.util.GetterUtil;
import com.liferay.portal.kernel.util.StringUtil;

import java.io.Serializable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;

/**
 * Lists the custom fragments of a site with their usages and propagates the
 * latest published version of a fragment to its usages
 * (FragmentEntryLinkLocalService.updateLatestChanges), one usage per
 * transaction, inside a serial background task.
 *
 * Execution state lives in the portal BackgroundTask table. Live progress and
 * the cancel flag are kept in memory on the node that runs the task.
 *
 * @author Custom
 */
@Component(service = FragmentPropagationService.class)
public class FragmentPropagationService {

	public static final int MAX_ERRORS = 50;

	public BackgroundTaskResult execute(BackgroundTask backgroundTask) {
		Map<String, Serializable> taskContextMap =
			backgroundTask.getTaskContextMap();

		long groupId = backgroundTask.getGroupId();
		boolean onlyOutdated = GetterUtil.getBoolean(
			taskContextMap.get("onlyOutdated"));
		long[] fragmentEntryIds = StringUtil.split(
			GetterUtil.getString(taskContextMap.get("fragmentEntryIds")), 0L);

		Progress progress = new Progress();

		_progresses.put(backgroundTask.getBackgroundTaskId(), progress);

		ServiceContext serviceContext = new ServiceContext();

		serviceContext.setCompanyId(backgroundTask.getCompanyId());
		serviceContext.setScopeGroupId(groupId);
		serviceContext.setUserId(backgroundTask.getUserId());

		ServiceContextThreadLocal.pushServiceContext(serviceContext);

		long start = System.currentTimeMillis();

		boolean failed = false;

		JSONObject resultJSONObject = _jsonFactory.createJSONObject();
		JSONArray fragmentsJSONArray = _jsonFactory.createJSONArray();
		JSONArray errorsJSONArray = _jsonFactory.createJSONArray();

		try {
			List<FragmentEntry> fragmentEntries = new ArrayList<>();

			for (long fragmentEntryId : fragmentEntryIds) {
				FragmentEntry fragmentEntry =
					_fragmentEntryLocalService.fetchFragmentEntry(
						fragmentEntryId);

				if ((fragmentEntry == null) ||
					(fragmentEntry.getGroupId() != groupId) ||
					fragmentEntry.isDraft()) {

					errorsJSONArray.put(
						"Fragment " + fragmentEntryId +
							" not found in this site, skipped");

					continue;
				}

				fragmentEntries.add(fragmentEntry);

				progress.total += _countLinks(fragmentEntry, onlyOutdated);
			}

			for (FragmentEntry fragmentEntry : fragmentEntries) {
				if (progress.cancelRequested) {
					break;
				}

				progress.current = fragmentEntry.getName();

				int[] counters = new int[3];

				ActionableDynamicQuery actionableDynamicQuery =
					_fragmentEntryLinkLocalService.getActionableDynamicQuery();

				actionableDynamicQuery.setAddCriteriaMethod(
					dynamicQuery -> _addCriteria(
						dynamicQuery, fragmentEntry, onlyOutdated));
				actionableDynamicQuery.setPerformActionMethod(
					(FragmentEntryLink fragmentEntryLink) -> {
						if (progress.cancelRequested) {
							throw new CancelledException();
						}

						counters[0]++;

						try {
							_fragmentEntryLinkLocalService.
								updateLatestChanges(
									fragmentEntryLink.
										getFragmentEntryLinkId());

							counters[1]++;
							progress.propagated++;
						}
						catch (Exception exception) {
							counters[2]++;
							progress.errors++;

							String message = "fragmentEntryLinkId=" + fragmentEntryLink.getFragmentEntryLinkId() + " plid=" + fragmentEntryLink.getPlid() + ": " + exception;
							_log.error(message, exception);

							if (errorsJSONArray.length() < MAX_ERRORS) {
								errorsJSONArray.put(message);
							}
						}

						progress.processed++;
					});

				try {
					actionableDynamicQuery.performActions();
				}
				catch (PortalException portalException) {

					// The cancel exception may be wrapped by the framework

					if (!progress.cancelRequested) {
						throw portalException;
					}

					if (_log.isDebugEnabled()) {
						_log.debug(portalException);
					}
				}

				fragmentsJSONArray.put(
					_jsonFactory.createJSONObject(
					).put(
						"errors", counters[2]
					).put(
						"fragmentEntryId", fragmentEntry.getFragmentEntryId()
					).put(
						"name", fragmentEntry.getName()
					).put(
						"propagated", counters[1]
					).put(
						"usages", counters[0]
					));
			}
		}
		catch (Exception exception) {
			if (!progress.cancelRequested) {
				_log.error(exception);

				errorsJSONArray.put(String.valueOf(exception));

				failed = true;
				progress.errors++;
			}
		}
		finally {
			ServiceContextThreadLocal.popServiceContext();

			_progresses.remove(backgroundTask.getBackgroundTaskId());
		}

		resultJSONObject.put(
			"cancelled", progress.cancelRequested
		).put(
			"durationMs", System.currentTimeMillis() - start
		).put(
			"errorMessages", errorsJSONArray
		).put(
			"errors", progress.errors
		).put(
			"fragments", fragmentsJSONArray
		).put(
			"onlyOutdated", onlyOutdated
		).put(
			"propagated", progress.propagated
		).put(
			"usages", progress.processed
		);

		int status = BackgroundTaskConstants.STATUS_SUCCESSFUL;

		if (progress.cancelRequested) {
			status = BackgroundTaskConstants.STATUS_CANCELLED;
		}
		else if (failed) {
			status = BackgroundTaskConstants.STATUS_FAILED;
		}

		return new BackgroundTaskResult(status, resultJSONObject.toString());
	}

	public JSONObject getExecutions(long groupId, Locale locale) {
		List<BackgroundTask> backgroundTasks = new ArrayList<>(
			_backgroundTaskManager.getBackgroundTasks(
				groupId, FragmentPropagationBackgroundTaskExecutor.CLASS_NAME));

		backgroundTasks.sort(
			Comparator.comparing(
				BackgroundTask::getCreateDate,
				Comparator.nullsLast(Comparator.reverseOrder())));

		JSONArray jsonArray = _jsonFactory.createJSONArray();
		JSONObject runningJSONObject = null;

		for (int i = 0; i < backgroundTasks.size(); i++) {
			BackgroundTask backgroundTask = backgroundTasks.get(i);

			JSONObject jsonObject = _toJSONObject(backgroundTask);

			if (!backgroundTask.isCompleted() && (runningJSONObject == null)) {
				runningJSONObject = jsonObject;
			}

			if (i < _HISTORY_SIZE) {
				jsonArray.put(jsonObject);
			}
		}

		return _jsonFactory.createJSONObject(
		).put(
			"items", jsonArray
		).put(
			"running", runningJSONObject
		).put(
			"total", backgroundTasks.size()
		);
	}

	public JSONObject getFragments(long groupId, Locale locale)
		throws PortalException {

		Group group = _groupLocalService.getGroup(groupId);

		DynamicQuery fragmentEntryDynamicQuery =
			_fragmentEntryLocalService.dynamicQuery();

		fragmentEntryDynamicQuery.add(
			RestrictionsFactoryUtil.eq("groupId", groupId));

		List<FragmentEntry> fragmentEntries =
			_fragmentEntryLocalService.dynamicQuery(fragmentEntryDynamicQuery);

		Set<Long> draftHeadIds = new HashSet<>();
		List<FragmentEntry> publishedFragmentEntries = new ArrayList<>();

		for (FragmentEntry fragmentEntry : fragmentEntries) {
			if (fragmentEntry.isDraft()) {
				draftHeadIds.add(fragmentEntry.getHeadId());
			}
			else {
				publishedFragmentEntries.add(fragmentEntry);
			}
		}

		publishedFragmentEntries.sort(
			Comparator.comparing(
				fragmentEntry -> StringUtil.toLowerCase(
					fragmentEntry.getName())));

		Map<Long, String> fragmentCollectionNames = new HashMap<>();
		JSONArray jsonArray = _jsonFactory.createJSONArray();

		for (FragmentEntry fragmentEntry : publishedFragmentEntries) {
			String fragmentCollectionName =
				fragmentCollectionNames.computeIfAbsent(
					fragmentEntry.getFragmentCollectionId(),
					fragmentCollectionId -> {
						FragmentCollection fragmentCollection =
							_fragmentCollectionLocalService.
								fetchFragmentCollection(fragmentCollectionId);

						if (fragmentCollection == null) {
							return "";
						}

						return fragmentCollection.getName();
					});

			DynamicQuery pagesDynamicQuery =
				_fragmentEntryLinkLocalService.dynamicQuery();

			_addCriteria(pagesDynamicQuery, fragmentEntry, false);

			jsonArray.put(
				_jsonFactory.createJSONObject(
				).put(
					"collection", fragmentCollectionName
				).put(
					"fragmentEntryId", fragmentEntry.getFragmentEntryId()
				).put(
					"fragmentEntryKey", fragmentEntry.getFragmentEntryKey()
				).put(
					"hasDraft",
					draftHeadIds.contains(fragmentEntry.getFragmentEntryId())
				).put(
					"modifiedDate", _getTime(fragmentEntry.getModifiedDate())
				).put(
					"name", fragmentEntry.getName()
				).put(
					"outdated", _countLinks(fragmentEntry, true)
				).put(
					"pages",
					_fragmentEntryLinkLocalService.dynamicQueryCount(
						pagesDynamicQuery,
						ProjectionFactoryUtil.countDistinct("plid"))
				).put(
					"type", FragmentConstants.getTypeLabel(
						fragmentEntry.getType())
				).put(
					"usages", _countLinks(fragmentEntry, false)
				));
		}

		return _jsonFactory.createJSONObject(
		).put(
			"autoPropagation", _isAutoPropagation(group.getCompanyId())
		).put(
			"fragments", jsonArray
		).put(
			"siteName", group.getDescriptiveName(locale)
		);
	}

	public JSONObject getUsages(
			long groupId, long fragmentEntryId, int start, int end,
			Locale locale)
		throws PortalException {

		FragmentEntry fragmentEntry = _getFragmentEntry(
			groupId, fragmentEntryId);

		DynamicQuery dynamicQuery =
			_fragmentEntryLinkLocalService.dynamicQuery();

		_addCriteria(dynamicQuery, fragmentEntry, false);

		dynamicQuery.addOrder(OrderFactoryUtil.asc("plid"));
		dynamicQuery.addOrder(OrderFactoryUtil.asc("fragmentEntryLinkId"));

		List<FragmentEntryLink> fragmentEntryLinks =
			_fragmentEntryLinkLocalService.dynamicQuery(
				dynamicQuery, start, end);

		Map<Long, Layout> layouts = new HashMap<>();
		JSONArray jsonArray = _jsonFactory.createJSONArray();

		for (FragmentEntryLink fragmentEntryLink : fragmentEntryLinks) {
			Layout layout = layouts.computeIfAbsent(
				fragmentEntryLink.getPlid(),
				_layoutLocalService::fetchLayout);

			Layout publishedLayout = layout;

			if ((layout != null) && layout.isDraftLayout()) {
				publishedLayout = layouts.computeIfAbsent(
					layout.getClassPK(), _layoutLocalService::fetchLayout);
			}

			JSONObject jsonObject = _jsonFactory.createJSONObject(
			).put(
				"draft", (layout != null) && layout.isDraftLayout()
			).put(
				"fragmentEntryLinkId", fragmentEntryLink.getFragmentEntryLinkId()
			).put(
				"lastPropagationDate",
				_getTime(fragmentEntryLink.getLastPropagationDate())
			).put(
				"outdated", _isOutdated(fragmentEntry, fragmentEntryLink)
			).put(
				"plid", fragmentEntryLink.getPlid()
			).put(
				"segmentsExperienceId",
				fragmentEntryLink.getSegmentsExperienceId()
			);

			if (publishedLayout != null) {
				jsonObject.put(
					"friendlyURL", publishedLayout.getFriendlyURL()
				).put(
					"name", publishedLayout.getName(locale)
				).put(
					"privateLayout", publishedLayout.isPrivateLayout()
				).put(
					"system", publishedLayout.isSystem()
				);
			}

			jsonArray.put(jsonObject);
		}

		return _jsonFactory.createJSONObject(
		).put(
			"fragmentEntryId", fragmentEntryId
		).put(
			"items", jsonArray
		).put(
			"name", fragmentEntry.getName()
		).put(
			"total",
			_fragmentEntryLinkLocalService.dynamicQueryCount(
				_newLinksDynamicQuery(fragmentEntry, false))
		);
	}

	public void requestCancel(long groupId, long backgroundTaskId)
		throws PortalException {

		BackgroundTask backgroundTask = _getBackgroundTask(
			groupId, backgroundTaskId);

		if (backgroundTask.isCompleted()) {
			throw new PortalException("The execution is already finished");
		}

		Progress progress = _progresses.get(backgroundTaskId);

		if (progress != null) {
			progress.cancelRequested = true;

			return;
		}

		if ((backgroundTask.getStatus() ==
				BackgroundTaskConstants.STATUS_NEW) ||
			(backgroundTask.getStatus() ==
				BackgroundTaskConstants.STATUS_QUEUED)) {

			_backgroundTaskManager.deleteBackgroundTask(backgroundTaskId);

			return;
		}

		throw new PortalException(
			"The execution is not running on this node. Retry from the node " +
				"that runs it or wait until it finishes");
	}

	public void deleteExecution(
			long groupId, long backgroundTaskId, boolean force)
		throws PortalException {

		BackgroundTask backgroundTask = _getBackgroundTask(
			groupId, backgroundTaskId);

		if (!backgroundTask.isCompleted()) {
			if (_progresses.containsKey(backgroundTaskId)) {
				throw new PortalException(
					"The execution is running. Cancel it first");
			}

			if (!force) {
				throw new PortalException(
					"The execution is not finished. Use force to remove a " +
						"stale execution");
			}
		}

		_backgroundTaskManager.deleteBackgroundTask(backgroundTaskId);
	}

	public long launch(
			User user, long groupId, long[] fragmentEntryIds,
			boolean onlyOutdated)
		throws PortalException {

		if (fragmentEntryIds.length == 0) {
			throw new PortalException("Select at least one fragment");
		}

		if (_backgroundTaskManager.getBackgroundTasksCount(
				groupId, FragmentPropagationBackgroundTaskExecutor.CLASS_NAME,
				false) > 0) {

			throw new ConflictException(
				"There is already an execution in progress in this site");
		}

		Map<Long, String> names = new LinkedHashMap<>();

		for (long fragmentEntryId : fragmentEntryIds) {
			FragmentEntry fragmentEntry = _getFragmentEntry(
				groupId, fragmentEntryId);

			names.put(fragmentEntryId, fragmentEntry.getName());
		}

		Map<String, Serializable> taskContextMap = new HashMap<>();

		taskContextMap.put(
			"fragmentEntryIds", StringUtil.merge(names.keySet(), ","));
		taskContextMap.put(
			"fragmentNames", StringUtil.merge(names.values(), ", "));
		taskContextMap.put("onlyOutdated", onlyOutdated);

		ServiceContext serviceContext = new ServiceContext();

		serviceContext.setCompanyId(user.getCompanyId());
		serviceContext.setScopeGroupId(groupId);
		serviceContext.setUserId(user.getUserId());

		BackgroundTask backgroundTask =
			_backgroundTaskManager.addBackgroundTask(
				user.getUserId(), groupId,
				"fragment-propagation",
				FragmentPropagationBackgroundTaskExecutor.CLASS_NAME,
				taskContextMap, serviceContext);

		return backgroundTask.getBackgroundTaskId();
	}

	public static class ConflictException extends PortalException {

		public ConflictException(String message) {
			super(message);
		}

	}

	private void _addCriteria(
		DynamicQuery dynamicQuery, FragmentEntry fragmentEntry,
		boolean onlyOutdated) {

		// Same criteria as FragmentEntryLinkLocalService.
		// getAllFragmentEntryLinksByFragmentEntry: since 2026.Q1 usages
		// reference the fragment by ERC and scope ERC instead of by ID

		Group group = _groupLocalService.fetchGroup(fragmentEntry.getGroupId());

		dynamicQuery.add(
			RestrictionsFactoryUtil.eq(
				"fragmentEntryERC", fragmentEntry.getExternalReferenceCode()));

		if (group != null) {
			dynamicQuery.add(
				RestrictionsFactoryUtil.or(
					RestrictionsFactoryUtil.eq(
						"fragmentEntryScopeERC",
						group.getExternalReferenceCode()),
					RestrictionsFactoryUtil.and(
						RestrictionsFactoryUtil.isNull("fragmentEntryScopeERC"),
						RestrictionsFactoryUtil.eq(
							"groupId", group.getGroupId()))));
		}
		else {
			dynamicQuery.add(
				RestrictionsFactoryUtil.eq(
					"groupId", fragmentEntry.getGroupId()));
		}

		dynamicQuery.add(RestrictionsFactoryUtil.eq("deleted", false));

		if (onlyOutdated && (fragmentEntry.getModifiedDate() != null)) {
			dynamicQuery.add(
				RestrictionsFactoryUtil.or(
					RestrictionsFactoryUtil.isNull("lastPropagationDate"),
					RestrictionsFactoryUtil.lt(
						"lastPropagationDate",
						fragmentEntry.getModifiedDate())));
		}
	}

	private int _countLinks(FragmentEntry fragmentEntry, boolean onlyOutdated) {
		return (int)_fragmentEntryLinkLocalService.dynamicQueryCount(
			_newLinksDynamicQuery(fragmentEntry, onlyOutdated));
	}

	private BackgroundTask _getBackgroundTask(
			long groupId, long backgroundTaskId)
		throws PortalException {

		BackgroundTask backgroundTask =
			_backgroundTaskManager.fetchBackgroundTask(backgroundTaskId);

		if ((backgroundTask == null) ||
			(backgroundTask.getGroupId() != groupId) ||
			!FragmentPropagationBackgroundTaskExecutor.CLASS_NAME.equals(
				backgroundTask.getTaskExecutorClassName())) {

			throw new PortalException(
				"Execution " + backgroundTaskId + " not found");
		}

		return backgroundTask;
	}

	private FragmentEntry _getFragmentEntry(long groupId, long fragmentEntryId)
		throws PortalException {

		FragmentEntry fragmentEntry =
			_fragmentEntryLocalService.fetchFragmentEntry(fragmentEntryId);

		if ((fragmentEntry == null) ||
			(fragmentEntry.getGroupId() != groupId) ||
			fragmentEntry.isDraft()) {

			throw new PortalException(
				"Fragment " + fragmentEntryId + " not found in this site");
		}

		return fragmentEntry;
	}

	private Long _getTime(Date date) {
		if (date == null) {
			return null;
		}

		return date.getTime();
	}

	private boolean _isAutoPropagation(long companyId) {
		try {
			FragmentServiceConfiguration fragmentServiceConfiguration =
				_configurationProvider.getCompanyConfiguration(
					FragmentServiceConfiguration.class, companyId);

			return fragmentServiceConfiguration.propagateChanges();
		}
		catch (Exception exception) {
			if (_log.isDebugEnabled()) {
				_log.debug(exception);
			}

			return false;
		}
	}

	private boolean _isOutdated(
		FragmentEntry fragmentEntry, FragmentEntryLink fragmentEntryLink) {

		Date lastPropagationDate = fragmentEntryLink.getLastPropagationDate();

		if (lastPropagationDate == null) {
			return true;
		}

		Date modifiedDate = fragmentEntry.getModifiedDate();

		if ((modifiedDate != null) && lastPropagationDate.before(modifiedDate)) {
			return true;
		}

		return false;
	}

	private DynamicQuery _newLinksDynamicQuery(
		FragmentEntry fragmentEntry, boolean onlyOutdated) {

		DynamicQuery dynamicQuery =
			_fragmentEntryLinkLocalService.dynamicQuery();

		_addCriteria(dynamicQuery, fragmentEntry, onlyOutdated);

		return dynamicQuery;
	}

	private JSONObject _toJSONObject(BackgroundTask backgroundTask) {
		Map<String, Serializable> taskContextMap =
			backgroundTask.getTaskContextMap();

		User user = _userLocalService.fetchUser(backgroundTask.getUserId());

		JSONObject jsonObject = _jsonFactory.createJSONObject(
		).put(
			"backgroundTaskId", backgroundTask.getBackgroundTaskId()
		).put(
			"completed", backgroundTask.isCompleted()
		).put(
			"completionDate", _getTime(backgroundTask.getCompletionDate())
		).put(
			"createDate", _getTime(backgroundTask.getCreateDate())
		).put(
			"fragmentEntryIds",
			GetterUtil.getString(taskContextMap.get("fragmentEntryIds"))
		).put(
			"fragmentNames",
			GetterUtil.getString(taskContextMap.get("fragmentNames"))
		).put(
			"onlyOutdated",
			GetterUtil.getBoolean(taskContextMap.get("onlyOutdated"))
		).put(
			"status", backgroundTask.getStatus()
		).put(
			"statusLabel", backgroundTask.getStatusLabel()
		).put(
			"userName", (user != null) ? user.getFullName() : ""
		);

		String statusMessage = backgroundTask.getStatusMessage();

		if ((statusMessage != null) && statusMessage.startsWith("{")) {
			try {
				jsonObject.put(
					"result", _jsonFactory.createJSONObject(statusMessage));
			}
			catch (Exception exception) {
				jsonObject.put("statusMessage", statusMessage);
			}
		}
		else if (statusMessage != null) {
			jsonObject.put("statusMessage", statusMessage);
		}

		Progress progress = _progresses.get(
			backgroundTask.getBackgroundTaskId());

		if (progress != null) {
			jsonObject.put(
				"progress",
				_jsonFactory.createJSONObject(
				).put(
					"cancelRequested", progress.cancelRequested
				).put(
					"current", progress.current
				).put(
					"errors", progress.errors
				).put(
					"processed", progress.processed
				).put(
					"propagated", progress.propagated
				).put(
					"total", progress.total
				));
		}

		return jsonObject;
	}

	private static final int _HISTORY_SIZE = 20;

	private static final Log _log = LogFactoryUtil.getLog(
		FragmentPropagationService.class);

	private static final Map<Long, Progress> _progresses =
		new ConcurrentHashMap<>();

	@Reference
	private BackgroundTaskManager _backgroundTaskManager;

	@Reference
	private ConfigurationProvider _configurationProvider;

	@Reference
	private FragmentCollectionLocalService _fragmentCollectionLocalService;

	@Reference
	private FragmentEntryLinkLocalService _fragmentEntryLinkLocalService;

	@Reference
	private FragmentEntryLocalService _fragmentEntryLocalService;

	@Reference
	private GroupLocalService _groupLocalService;

	@Reference
	private JSONFactory _jsonFactory;

	@Reference
	private LayoutLocalService _layoutLocalService;

	@Reference
	private UserLocalService _userLocalService;

	private static class CancelledException extends PortalException {
	}

	private static class Progress {

		private volatile boolean cancelRequested;
		private volatile String current;
		private volatile int errors;
		private volatile int processed;
		private volatile int propagated;
		private volatile int total;

	}

}
