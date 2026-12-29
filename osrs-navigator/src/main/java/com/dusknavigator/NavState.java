package com.dusknavigator;

import com.dusknavigator.guide.GuideStep;
import com.dusknavigator.guide.Need;
import com.dusknavigator.plan.PlanStep;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import lombok.Builder;
import lombok.Value;

/** Everything the overlays and side panel show. Replaced each game tick, never edited. */
@Value
@Builder
class NavState
{
	enum Activity
	{
		IDLE("AWAITING YOUR CLICK"), MOVING("MOVING"), BUSY("WORKING"), COMBAT("IN COMBAT");

		final String label;

		Activity(String label)
		{
			this.label = label;
		}
	}

	static final NavState EMPTY = NavState.builder().build();

	boolean loggedIn;
	@Builder.Default
	List<PlanStep> plan = Collections.emptyList();
	/** Null when every goal is met. */
	PlanStep current;
	GuideStep step;
	int stepIndex;
	int stepCount;
	@Builder.Default
	List<Detection> detections = Collections.emptyList();
	@Builder.Default
	Activity activity = Activity.IDLE;
	/** Tiles to the step's location, or -1 when unknown or on another floor. */
	@Builder.Default
	int distance = -1;
	/** For example "142 actions left". */
	String progress;
	String warning;
	/** Item id to how many the player carries or wears. */
	@Builder.Default
	Map<Integer, Integer> carried = Collections.emptyMap();

	int has(Need need)
	{
		return carried.getOrDefault(need.getItemId(), 0);
	}

	Detection target()
	{
		return detections.isEmpty() || !detections.get(0).isTarget() ? null : detections.get(0);
	}
}
