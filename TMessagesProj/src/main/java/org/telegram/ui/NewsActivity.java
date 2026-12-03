package org.telegram.ui;

import android.content.Context;
import android.view.View;

import org.telegram.ui.ActionBar.BaseFragment;

/** News feed is disabled. */
public class NewsActivity extends BaseFragment implements MainTabsActivity.TabFragmentDelegate {
    @Override
    public View createView(Context context) {
        fragmentView = new View(context);
        return fragmentView;
    }
}
