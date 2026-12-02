/*
 * Copyright (C) 2015 The Android Open Source Project
 * Copyright (C) 2024-2025 The LineageOS Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.android.messaging.ui.conversationlist;

import android.app.Activity;
import android.content.Context;
import android.database.Cursor;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Bundle;
import android.os.Parcelable;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewGroup.MarginLayoutParams;
import android.view.ViewPropertyAnimator;
import android.view.accessibility.AccessibilityManager;
import android.widget.AbsListView;

import androidx.annotation.NonNull;
import androidx.core.view.ViewGroupCompat;
import androidx.fragment.app.Fragment;
import androidx.loader.app.LoaderManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.android.messaging.R;
import com.android.messaging.datamodel.DataModel;
import com.android.messaging.datamodel.binding.Binding;
import com.android.messaging.datamodel.binding.BindingBase;
import com.android.messaging.datamodel.data.ConversationListData;
import com.android.messaging.datamodel.data.ConversationListData.ConversationListDataListener;
import com.android.messaging.datamodel.data.ConversationListItemData;
import com.android.messaging.ui.ListEmptyView;
import com.android.messaging.ui.SnackBarInteraction;
import com.android.messaging.ui.UIIntents;
import com.android.messaging.util.AccessibilityUtil;
import com.android.messaging.util.ImeUtil;
import com.android.messaging.util.LogUtil;
import com.android.messaging.util.UiUtils;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;

import java.util.ArrayList;
import java.util.List;

/**
 * Shows a list of conversations.
 */
public class ConversationListFragment extends Fragment implements ConversationListDataListener,
        ConversationListItemView.HostInterface {
    private static final String BUNDLE_ARCHIVED_MODE = "archived_mode";
    private static final String BUNDLE_FORWARD_MESSAGE_MODE = "forward_message_mode";

    private MenuItem mShowBlockedMenuItem;
    private boolean mArchiveMode;
    private boolean mBlockedAvailable;
    private boolean mForwardMessageMode;

    public interface ConversationListFragmentHost {
        void onConversationClick(final ConversationListData listData,
                                        final ConversationListItemData conversationListItemData,
                                        final boolean isLongClick,
                                        final ConversationListItemView conversationView);
        void onCreateConversationClick();
        boolean isConversationSelected(final String conversationId);
        boolean isSwipeAnimatable();
        boolean isSelectionMode();
        boolean hasWindowFocus();
    }

    private ConversationListFragmentHost mHost;
    private RecyclerView mRecyclerView;
    private ExtendedFloatingActionButton mStartNewConversationButton;
    private ListEmptyView mEmptyListMessageView;
    private ConversationListAdapter mAdapter;
    private View mEmptyState;
    private View mEmptyIntro;
    private boolean mSearchMode;
    private RecyclerView.Adapter<RecyclerView.ViewHolder> mIntroAdapter;

    // Saved Instance State Data - only for temporal data which is nice to maintain but not
    // critical for correctness.
    private static final String SAVED_INSTANCE_STATE_LIST_VIEW_STATE_KEY =
            "conversationListViewState";
    private Parcelable mListState;

    final Binding<ConversationListData> mListBinding = BindingBase.createBinding(this);

    public static ConversationListFragment createArchivedConversationListFragment() {
        return createConversationListFragment(BUNDLE_ARCHIVED_MODE);
    }

    public static ConversationListFragment createForwardMessageConversationListFragment() {
        return createConversationListFragment(BUNDLE_FORWARD_MESSAGE_MODE);
    }

    public static ConversationListFragment createConversationListFragment(String modeKeyName) {
        final ConversationListFragment fragment = new ConversationListFragment();
        if (modeKeyName != null) {
            final Bundle bundle = new Bundle();
            bundle.putBoolean(modeKeyName, true);
            fragment.setArguments(bundle);
        }
        return fragment;
    }

    /**
     * {@inheritDoc} from Fragment
     */
    @Override
    public void onCreate(final Bundle bundle) {
        super.onCreate(bundle);
        mListBinding.getData().init(LoaderManager.getInstance(this), mListBinding);
        mAdapter = new ConversationListAdapter(getActivity(), null, this);
    }

    @Override
    public void onResume() {
        super.onResume();

        mHost = (ConversationListFragmentHost) getActivity();
        setScrolledToNewestConversationIfNeeded();

        updateUi();
    }

    public void setScrolledToNewestConversationIfNeeded() {
        if (mRecyclerView != null && mHost != null && !mSearchMode && !mArchiveMode
                && !mForwardMessageMode
                && isScrolledToFirstConversation()
                && mHost.hasWindowFocus()) {
            mListBinding.getData().setScrolledToNewestConversation(true);
        }
    }

    private boolean isScrolledToFirstConversation() {
        int firstItemPosition = ((LinearLayoutManager) mRecyclerView.getLayoutManager())
                .findFirstCompletelyVisibleItemPosition();
        return firstItemPosition == 0 || (!mArchiveMode && !mForwardMessageMode
                && firstItemPosition == 1);
    }

    /**
     * {@inheritDoc} from Fragment
     */
    @Override
    public void onDestroy() {
        super.onDestroy();
        mListBinding.unbind();
        mHost = null;
    }

    /**
     * {@inheritDoc} from Fragment
     */
    @Override
    public View onCreateView(final LayoutInflater inflater, final ViewGroup container,
            final Bundle savedInstanceState) {
        final ViewGroup rootView = (ViewGroup) inflater.inflate(R.layout.conversation_list_fragment,
                container, false);
        mRecyclerView = rootView.findViewById(android.R.id.list);
        mEmptyListMessageView = rootView.findViewById(R.id.no_conversations_view);
        mEmptyState = rootView.findViewById(R.id.expressive_empty_state);
        mEmptyIntro = rootView.findViewById(R.id.expressive_empty_intro);
        final boolean mainList = !mArchiveMode && !mForwardMessageMode;
        mEmptyIntro.setVisibility(mainList ? View.VISIBLE : View.GONE);
        bindSearchPill(mEmptyIntro);
        mEmptyListMessageView.setImageHint(mArchiveMode ? R.drawable.expressive_archive_illustration
                : mainList ? R.drawable.expressive_message_illustration : R.drawable.ic_oobe_conv_list);
        if (mArchiveMode) {
            final float density = getResources().getDisplayMetrics().density;
            final int inset = Math.round(24 * density);
            final int padding = Math.round(20 * density);
            mEmptyState.setPadding(0, 0, 0, 0);
            mRecyclerView.setPadding(mRecyclerView.getPaddingLeft(), mRecyclerView.getPaddingTop(),
                    mRecyclerView.getPaddingRight(), Math.round(12 * density));
            final android.widget.FrameLayout.LayoutParams cardParams =
                    (android.widget.FrameLayout.LayoutParams) mEmptyListMessageView.getLayoutParams();
            cardParams.setMargins(inset, 0, inset, 0);
            mEmptyListMessageView.setLayoutParams(cardParams);
            mEmptyListMessageView.setBackgroundResource(R.drawable.expressive_archive_empty_card);
            mEmptyListMessageView.setPadding(padding, padding, padding, padding);
            final android.widget.TextView hint =
                    mEmptyListMessageView.findViewById(R.id.empty_text_hint);
            hint.setTextColor(requireContext().getColor(R.color.expressive_heading));
            hint.setTextSize(16);
            final android.widget.LinearLayout.LayoutParams hintParams =
                    (android.widget.LinearLayout.LayoutParams) hint.getLayoutParams();
            hintParams.setMarginStart(0);
            hintParams.setMarginEnd(0);
            hintParams.topMargin = Math.round(12 * density);
            hint.setLayoutParams(hintParams);
        }
        // The default behavior for default layout param generation by LinearLayoutManager is to
        // provide width and height of WRAP_CONTENT, but this is not desirable for
        // ConversationListFragment; the view in each row should be a width of MATCH_PARENT so that
        // the entire row is tappable.
        final Activity activity = getActivity();
        final LinearLayoutManager manager = new LinearLayoutManager(activity) {
            @Override
            public RecyclerView.LayoutParams generateDefaultLayoutParams() {
                return new RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
            }
        };
        mRecyclerView.setLayoutManager(manager);
        mRecyclerView.setHasFixedSize(true);
        if (mainList) {
            // Keep the intro in the scrolling content, not in the pinned action bar.
            final RecyclerView.Adapter<RecyclerView.ViewHolder> intro =
                    new RecyclerView.Adapter<RecyclerView.ViewHolder>() {
                @Override
                public long getItemId(int position) { return 0L; }
                @Override
                public int getItemCount() { return mSearchMode ? 0 : 1; }
                @NonNull
                @Override
                public RecyclerView.ViewHolder onCreateViewHolder(
                        @NonNull ViewGroup parent, int viewType) {
                    final View header = LayoutInflater.from(parent.getContext())
                            .inflate(R.layout.expressive_intro, parent, false);
                    bindSearchPill(header);
                    return new RecyclerView.ViewHolder(header) {};
                }
                @Override
                public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder,
                        int position) {}
            };
            mIntroAdapter = intro;
            intro.setHasStableIds(true);
            final androidx.recyclerview.widget.ConcatAdapter.Config config =
                    new androidx.recyclerview.widget.ConcatAdapter.Config.Builder()
                            .setStableIdMode(androidx.recyclerview.widget.ConcatAdapter.Config
                                    .StableIdMode.ISOLATED_STABLE_IDS).build();
            mRecyclerView.setAdapter(new androidx.recyclerview.widget.ConcatAdapter(
                    config, intro, mAdapter));
        } else {
            mRecyclerView.setAdapter(mAdapter);
        }
        mRecyclerView.addOnScrollListener(new RecyclerView.OnScrollListener() {
            int mCurrentState = AbsListView.OnScrollListener.SCROLL_STATE_IDLE;

            @Override
            public void onScrolled(@NonNull final RecyclerView recyclerView, final int dx,
                                   final int dy) {
                if (mCurrentState == AbsListView.OnScrollListener.SCROLL_STATE_TOUCH_SCROLL
                        || mCurrentState == AbsListView.OnScrollListener.SCROLL_STATE_FLING) {
                    ImeUtil.get().hideImeKeyboard(getActivity(), mRecyclerView);
                }

                updateCollapsedSearch();
                if (isScrolledToFirstConversation()) {
                    setScrolledToNewestConversationIfNeeded();
                } else {
                    mListBinding.getData().setScrolledToNewestConversation(false);
                }
            }

            @Override
            public void onScrollStateChanged(@NonNull final RecyclerView recyclerView,
                                             final int newState) {
                mCurrentState = newState;
            }
        });
        mRecyclerView.addOnItemTouchListener(new ConversationListSwipeHelper(mRecyclerView));

        if (savedInstanceState != null) {
            mListState = savedInstanceState.getParcelable(SAVED_INSTANCE_STATE_LIST_VIEW_STATE_KEY,
                    Parcelable.class);
        }

        mStartNewConversationButton = rootView.findViewById(R.id.start_new_conversation_button);
        if (mArchiveMode || mForwardMessageMode) {
            mStartNewConversationButton.setVisibility(View.GONE);
        } else {
            mStartNewConversationButton.setVisibility(View.VISIBLE);
            mStartNewConversationButton.setOnClickListener(clickView ->
                    mHost.onCreateConversationClick());
        }

        // The root view has a non-null background, which by default is deemed by the framework
        // to be a "transition group," where all child views are animated together during an
        // activity transition. However, we want each individual items in the recycler view to
        // show explode animation themselves, so we explicitly tag the root view to be a non-group.
        ViewGroupCompat.setTransitionGroup(rootView, false);

        setHasOptionsMenu(true);
        return rootView;
    }

    @Override
    public void onAttach(@NonNull final Context context) {
        super.onAttach(context);
        LogUtil.v(LogUtil.BUGLE_TAG, "Attaching List");
        final Bundle arguments = getArguments();
        if (arguments != null) {
            mArchiveMode = arguments.getBoolean(BUNDLE_ARCHIVED_MODE, false);
            mForwardMessageMode = arguments.getBoolean(BUNDLE_FORWARD_MESSAGE_MODE, false);
        }
        mListBinding.bind(DataModel.get().createConversationListData(context, this, mArchiveMode));
    }


    @Override
    public void onSaveInstanceState(@NonNull final Bundle outState) {
        super.onSaveInstanceState(outState);
        if (mListState != null) {
            outState.putParcelable(SAVED_INSTANCE_STATE_LIST_VIEW_STATE_KEY, mListState);
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        mListState = mRecyclerView.getLayoutManager().onSaveInstanceState();
        mListBinding.getData().setScrolledToNewestConversation(false);
    }

    @Override
    public void onConversationListCursorUpdated(final ConversationListData data,
            final Cursor cursor) {
        mListBinding.ensureBound(data);
        final Cursor oldCursor = mAdapter.swapCursor(cursor);
        updateEmptyListUi(cursor == null || cursor.getCount() == 0);
        if (mListState != null && cursor != null && oldCursor == null) {
            mRecyclerView.getLayoutManager().onRestoreInstanceState(mListState);
        }
    }

    private final android.graphics.Rect mSearchPillBounds = new android.graphics.Rect();

    private void updateCollapsedSearch() {
        if (mSearchMode || mArchiveMode || mForwardMessageMode
                || !(getActivity() instanceof ConversationListActivity)) return;
        boolean hidden = false;
        if (mRecyclerView != null && mRecyclerView.isShown() && mRecyclerView.getChildCount() > 0) {
            final RecyclerView.ViewHolder header = mRecyclerView.findViewHolderForAdapterPosition(0);
            final View pill = header == null ? null
                    : header.itemView.findViewById(R.id.expressive_search_pill);
            hidden = pill == null || !pill.isAttachedToWindow() || !pill.isShown()
                    || !pill.getGlobalVisibleRect(mSearchPillBounds);
        }
        ((ConversationListActivity) getActivity()).setSearchPillHidden(hidden);
    }

    private void bindSearchPill(final View header) {
        final View search = header.findViewById(R.id.expressive_search_pill);
        search.setVisibility(!mArchiveMode && !mForwardMessageMode ? View.VISIBLE : View.GONE);
        search.setOnClickListener(v -> {
            if (getActivity() instanceof ConversationListActivity && mHost != null && !mHost.isSelectionMode()) {
                ((ConversationListActivity) getActivity()).setSearchMode(true);
            }
        });
    }

    public boolean hasBlockedParticipants() {
        return mBlockedAvailable;
    }

    public void setConversationSearch(final boolean active, final String query) {
        if (mSearchMode != active) {
            mSearchMode = active;
            if (mIntroAdapter != null) {
                mIntroAdapter.notifyDataSetChanged();
            }
            if (mEmptyState != null && mAdapter != null) {
                updateEmptyListUi(mAdapter.getItemCount() == 0);
            }
            if (active) {
                mListBinding.getData().setScrolledToNewestConversation(false);
            }
        }
        mListBinding.getData().setSearchQuery(active ? query : "");
    }

    @Override
    public void setBlockedParticipantsAvailable(final boolean blockedAvailable) {
        mBlockedAvailable = blockedAvailable;
        if (mShowBlockedMenuItem != null) {
            mShowBlockedMenuItem.setVisible(blockedAvailable);
        }
    }

    public void updateUi() {
        mAdapter.notifyDataSetChanged();
    }

    @Override
    public void onPrepareOptionsMenu(@NonNull final Menu menu) {
        super.onPrepareOptionsMenu(menu);
        final MenuItem startNewConversationMenuItem =
                menu.findItem(R.id.action_start_new_conversation);
        if (startNewConversationMenuItem != null) {
            // It is recommended for the Floating Action button functionality to be duplicated as a
            // menu
            AccessibilityManager accessibilityManager = (AccessibilityManager)
                    requireActivity().getSystemService(Context.ACCESSIBILITY_SERVICE);
            startNewConversationMenuItem.setVisible(accessibilityManager
                    .isTouchExplorationEnabled());
        }

        final MenuItem archive = menu.findItem(R.id.action_show_archived);
        if (archive != null) {
            archive.setVisible(true);
        }
    }

    @Override
    public void onCreateOptionsMenu(@NonNull final Menu menu,
                                    @NonNull final MenuInflater inflater) {
        if (!isAdded()) {
            // Guard against being called before we're added to the activity
            return;
        }

        mShowBlockedMenuItem = menu.findItem(R.id.action_show_blocked_contacts);
        if (mShowBlockedMenuItem != null) {
            mShowBlockedMenuItem.setVisible(mBlockedAvailable);
        }
    }

    /**
     * {@inheritDoc} from ConversationListItemView.HostInterface
     */
    @Override
    public void onConversationClicked(final ConversationListItemData conversationListItemData,
            final boolean isLongClick, final ConversationListItemView conversationView) {
        final ConversationListData listData = mListBinding.getData();
        mHost.onConversationClick(listData, conversationListItemData, isLongClick,
                conversationView);
    }

    /**
     * {@inheritDoc} from ConversationListItemView.HostInterface
     */
    @Override
    public boolean isConversationSelected(final String conversationId) {
        return mHost.isConversationSelected(conversationId);
    }

    @Override
    public boolean isSwipeAnimatable() {
        return mHost.isSwipeAnimatable();
    }

    // Show and hide empty list UI as needed with appropriate text based on view specifics
    private void updateEmptyListUi(final boolean isEmpty) {
        mEmptyState.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        mEmptyIntro.setVisibility(!mSearchMode && !mArchiveMode && !mForwardMessageMode
                ? View.VISIBLE : View.GONE);
        mRecyclerView.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
        mRecyclerView.post(this::updateCollapsedSearch);
        if (!mArchiveMode && !mForwardMessageMode) {
            final android.widget.FrameLayout.LayoutParams lp =
                    (android.widget.FrameLayout.LayoutParams) mStartNewConversationButton.getLayoutParams();
            lp.gravity = android.view.Gravity.BOTTOM | (isEmpty
                    ? android.view.Gravity.CENTER_HORIZONTAL : android.view.Gravity.END);
            mStartNewConversationButton.setLayoutParams(lp);
        }
        if (isEmpty) {
            int emptyListText;
            if (mSearchMode) {
                emptyListText = R.string.expressive_search_no_results;
            } else if (!mListBinding.getData().getHasFirstSyncCompleted()) {
                emptyListText = R.string.conversation_list_first_sync_text;
            } else if (mArchiveMode) {
                emptyListText = R.string.archived_conversation_list_empty_text;
            } else {
                emptyListText = R.string.conversation_list_empty_text;
            }
            mEmptyListMessageView.setTextHint(emptyListText);
            mEmptyListMessageView.setVisibility(View.VISIBLE);
            mEmptyListMessageView.setIsImageVisible(!mSearchMode
                    && (mArchiveMode || mForwardMessageMode));
            mEmptyListMessageView.setIsVerticallyCentered(true);
        } else {
            mEmptyListMessageView.setVisibility(View.GONE);
        }
    }

    @Override
    public List<SnackBarInteraction> getSnackBarInteractions() {
        final List<SnackBarInteraction> interactions = new ArrayList<>(1);
        final SnackBarInteraction fabInteraction =
                new SnackBarInteraction.BasicSnackBarInteraction(mStartNewConversationButton);
        interactions.add(fabInteraction);
        return interactions;
    }

    private ViewPropertyAnimator getNormalizedFabAnimator() {
        return mStartNewConversationButton.animate()
                .setInterpolator(UiUtils.DEFAULT_INTERPOLATOR)
                .setDuration(getActivity().getResources().getInteger(
                        R.integer.fab_animation_duration_ms));
    }

    public void dismissFab() {
        // To prevent clicking while animating.
        mStartNewConversationButton.setEnabled(false);
        final MarginLayoutParams lp =
                (MarginLayoutParams) mStartNewConversationButton.getLayoutParams();
        final float fabWidthWithLeftRightMargin = mStartNewConversationButton.getWidth()
                + lp.leftMargin + lp.rightMargin;
        final int direction = AccessibilityUtil.isLayoutRtl(mStartNewConversationButton) ? -1 : 1;
        getNormalizedFabAnimator().translationX(direction * fabWidthWithLeftRightMargin);
    }

    public void showFab() {
        getNormalizedFabAnimator().translationX(0).withEndAction(() -> {
            // Re-enable clicks after the animation.
            mStartNewConversationButton.setEnabled(true);
        });
    }

    @Override
    public void startFullScreenPhotoViewer(
            final Uri initialPhoto, final Rect initialPhotoBounds, final Uri photosUri) {
        UIIntents.get().launchFullScreenPhotoViewer(
                getActivity(), initialPhoto, initialPhotoBounds, photosUri);
    }

    @Override
    public void startFullScreenVideoViewer(final Uri videoUri) {
        UIIntents.get().launchFullScreenVideoViewer(getActivity(), videoUri);
    }

    @Override
    public boolean isSelectionMode() {
        return mHost != null && mHost.isSelectionMode();
    }
}
