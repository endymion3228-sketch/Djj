package com.mk.autoaccept;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.SharedPreferences;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class AutoAcceptService extends AccessibilityService {

    private static final String TAG = "MK_AutoAccept";
    private boolean isProcessing = false;
    private Handler handler = new Handler(Looper.getMainLooper());

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event.getEventType() != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED &&
            event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            return;
        }

        if (isProcessing) return;

        AccessibilityNodeInfo rootNode = getRootInActiveWindow();
        if (rootNode == null) return;

        SharedPreferences prefs = getSharedPreferences("MK_PREFS", MODE_PRIVATE);
        if (!prefs.getBoolean("service_enabled", true)) return;

        int delay = Integer.parseInt(prefs.getString("delay", "1000"));
        boolean isAutoMode = prefs.getBoolean("auto_mode", true);

        if (isOrderDetailScreen(rootNode)) {
            handleOrderDetailScreen(rootNode, delay);
        } else if (isAutoMode) {
            List<String> activeStores = getActiveKeywords(prefs, "stores_json");
            List<String> activeDests = getActiveKeywords(prefs, "destinations_json");
            findAndAcceptCall(rootNode, activeStores, activeDests, delay);
        }
    }

    private List<String> getActiveKeywords(SharedPreferences prefs, String key) {
        List<String> list = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(prefs.getString(key, "[]"));
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                if (obj.getBoolean("active")) {
                    String keyword = obj.getString("keyword").trim();
                    if (!keyword.isEmpty()) list.add(keyword.toLowerCase());
                }
            }
        } catch (Exception e) {}
        return list;
    }

    private boolean isOrderDetailScreen(AccessibilityNodeInfo rootNode) {
        return !rootNode.findAccessibilityNodeInfosByText("오더배차").isEmpty() || 
               !rootNode.findAccessibilityNodeInfosByText("배차하기").isEmpty();
    }

    private void handleOrderDetailScreen(AccessibilityNodeInfo rootNode, int delay) {
        List<AccessibilityNodeInfo> acceptButtons = rootNode.findAccessibilityNodeInfosByText("배차하기");
        if (!acceptButtons.isEmpty()) {
            AccessibilityNodeInfo acceptButton = acceptButtons.get(0);
            if (acceptButton.isClickable()) {
                isProcessing = true;
                handler.postDelayed(() -> {
                    performClick(acceptButton);
                    isProcessing = false;
                }, delay);
            }
        }
    }

    private void findAndAcceptCall(AccessibilityNodeInfo rootNode, List<String> activeStores, List<String> activeDests, int delay) {
        List<AccessibilityNodeInfo> clickableNodes = rootNode.findAccessibilityNodeInfosByViewId("android:id/content");
        if (clickableNodes.isEmpty()) clickableNodes = rootNode.findAccessibilityNodeInfosByText("신규");

        for (AccessibilityNodeInfo node : clickableNodes) {
            if (node == null || !node.isClickable()) continue;

            String storeName = findTextInNode(node, Pattern.compile("\(A\)(.*?)\[주[0-9]+\]", Pattern.CASE_INSENSITIVE));
            String destination = findTextInNode(node, Pattern.compile("([가-힣0-9\-]+동 [0-9\-]+)", Pattern.CASE_INSENSITIVE));

            boolean matchStore = activeStores.isEmpty() || matchesAny(storeName, activeStores);
            boolean matchDest = activeDests.isEmpty() || matchesAny(destination, activeDests);

            if (matchStore && matchDest && (!activeStores.isEmpty() || !activeDests.isEmpty())) {
                isProcessing = true;
                handler.postDelayed(() -> {
                    performClick(node);
                    isProcessing = false;
                }, delay);
                return;
            }
        }
    }

    private boolean matchesAny(String text, List<String> keywords) {
        if (text == null) return false;
        String lowerText = text.toLowerCase();
        for (String kw : keywords) {
            if (lowerText.contains(kw)) return true;
        }
        return false;
    }

    private String findTextInNode(AccessibilityNodeInfo node, Pattern pattern) {
        if (node == null) return null;
        if (node.getText() != null) {
            Matcher matcher = pattern.matcher(node.getText().toString());
            if (matcher.find()) return matcher.group(1);
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            String result = findTextInNode(node.getChild(i), pattern);
            if (result != null) return result;
        }
        return null;
    }

    private void performClick(AccessibilityNodeInfo node) {
        Rect bounds = new Rect();
        node.getBoundsInScreen(bounds);
        Path clickPath = new Path();
        clickPath.moveTo(bounds.centerX(), bounds.centerY());
        GestureDescription.StrokeDescription clickStroke = new GestureDescription.StrokeDescription(clickPath, 0, 100);
        GestureDescription.Builder clickBuilder = new GestureDescription.Builder();
        clickBuilder.addStroke(clickStroke);
        dispatchGesture(clickBuilder.build(), null, null);
    }

    @Override public void onInterrupt() {}
}
