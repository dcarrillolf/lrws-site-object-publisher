package com.custom.site.fragment.propagation.background.task;

import com.custom.site.fragment.propagation.service.FragmentPropagationService;

import com.liferay.portal.kernel.backgroundtask.BackgroundTask;
import com.liferay.portal.kernel.backgroundtask.BackgroundTaskExecutor;
import com.liferay.portal.kernel.backgroundtask.BackgroundTaskResult;
import com.liferay.portal.kernel.backgroundtask.BaseBackgroundTaskExecutor;
import com.liferay.portal.kernel.backgroundtask.display.BackgroundTaskDisplay;

import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;

/**
 * Runs a fragment propagation using the portal Background Task framework, so
 * the execution state (queued, in progress, successful, failed) is persisted
 * in the standard BackgroundTask table without any custom data model.
 *
 * The executor is serial: the framework holds a cluster lock while a task is
 * running, so a second propagation is queued instead of running concurrently
 * against the same rows.
 *
 * @author Custom
 */
@Component(
	property = "background.task.executor.class.name=com.custom.site.fragment.propagation.background.task.FragmentPropagationBackgroundTaskExecutor",
	service = BackgroundTaskExecutor.class
)
public class FragmentPropagationBackgroundTaskExecutor
	extends BaseBackgroundTaskExecutor {

	public static final String CLASS_NAME =
		FragmentPropagationBackgroundTaskExecutor.class.getName();

	@Override
	public BackgroundTaskExecutor clone() {
		return this;
	}

	@Override
	public BackgroundTaskResult execute(BackgroundTask backgroundTask)
		throws Exception {

		return _fragmentPropagationService.execute(backgroundTask);
	}

	@Override
	public BackgroundTaskDisplay getBackgroundTaskDisplay(
		BackgroundTask backgroundTask) {

		return null;
	}

	@Override
	public boolean isSerial() {
		return true;
	}

	@Reference
	private FragmentPropagationService _fragmentPropagationService;

}
