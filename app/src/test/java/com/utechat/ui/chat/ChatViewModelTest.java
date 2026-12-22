package com.utechat.ui.chat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import com.utechat.R;
import com.utechat.data.local.entity.ConversationMemberEntity;
import com.utechat.data.local.entity.MessageEntity;
import com.utechat.data.local.entity.MessageReactionEntity;
import com.utechat.data.local.entity.StickerEntity;
import com.utechat.data.media.MediaPreparationHelper;
import com.utechat.data.repository.ChatRepository;
import com.utechat.data.repository.ChatResult;
import com.utechat.data.repository.ContactsRepository;
import com.utechat.data.translate.MessageTranslationManager;
import java.util.List;
import java.util.Map;
import org.junit.Rule;
import org.junit.Test;

/** Kiểm logic ViewModel của 05-08/05-09 trên JVM: xoay màn hình, báo đọc, biểu ngữ, tạo nhóm, rời nhóm, kiểu tin. */
public class ChatViewModelTest {
    @Rule public InstantTaskExecutorRule instant = new InstantTaskExecutorRule();

    private ChatRepository repo() {
        ChatRepository r = mock(ChatRepository.class);
        when(r.currentUserId()).thenReturn("me");
        when(r.observeVisibleMessages(anyString(), anyInt())).thenReturn(new MutableLiveData<>(List.of()));
        return r;
    }

    @Test public void roomKeepsStateAndExpandsWindowForOldTarget() {
        ChatRepository r = repo();
        when(r.computeWindowLimitForMessage("c1", 7L, ChatRoomViewModel.PAGE)).thenReturn(new MutableLiveData<>(120));
        SavedStateHandle state = new SavedStateHandle(Map.of("conversationId", "c1", "targetMessageLocalId", 7L));
        ChatRoomViewModel vm = new ChatRoomViewModel(state, r, mock(ContactsRepository.class));
        // Tin đích nằm ngoài 50 tin mới nhất: cửa sổ nới tới số repository tính ra, và đích chờ cuộn.
        assertEquals(Integer.valueOf(120), state.get("windowLimit"));
        assertEquals(Long.valueOf(7L), vm.pendingScroll.getValue());
        // Tạo lại ViewModel (xoay màn hình) với cùng state: không cuộn tới đích lần nữa.
        ChatRoomViewModel again = new ChatRoomViewModel(state, r, mock(ContactsRepository.class));
        assertNull(again.pendingScroll.getValue());
        verify(r, times(1)).computeWindowLimitForMessage("c1", 7L, ChatRoomViewModel.PAGE);
    }

    @Test public void ensureInitialHistoryLoadsOlderMessagesOnceForShortBootstrappedRoom() {
        ChatRepository r = repo();
        MessageEntity last = msg("peer", "TEXT", "SENT");
        last.setServerId(135L);
        when(r.observeVisibleMessages(eq("c1"), anyInt())).thenReturn(new MutableLiveData<>(List.of(last)));
        when(r.loadOlderMessages("c1", 135L, ChatRoomViewModel.PAGE))
                .thenReturn(new MutableLiveData<>(ChatResult.error("NETWORK")))
                .thenReturn(new MutableLiveData<>(ChatResult.ok(34)));

        SavedStateHandle state = new SavedStateHandle(Map.of("conversationId", "c1"));
        ChatRoomViewModel vm = new ChatRoomViewModel(state, r, mock(ContactsRepository.class));
        vm.getMessages().observeForever(ignored -> {});

        // Nhóm read-only không được tải lịch sử server.
        vm.ensureInitialHistory(true);
        verify(r, never()).loadOlderMessages(anyString(), any(), anyInt());

        // Lần đầu lỗi mạng -> lần gọi kế tiếp (khi WS nối lại) được phép thử lại và kéo đủ 34 tin cũ.
        vm.ensureInitialHistory(false);
        vm.ensureInitialHistory(false);
        // Đã tải xong và chạm đáy (34 < 50): gọi thêm không bắn request trùng.
        vm.ensureInitialHistory(false);

        verify(r, times(2)).loadOlderMessages("c1", 135L, ChatRoomViewModel.PAGE);
        assertEquals(Integer.valueOf(ChatRoomViewModel.PAGE + 34), state.get("windowLimit"));
    }

    @Test public void readReceiptOnlyWhenResumedAndForVisibleWatermark() {
        ChatRepository r = repo();
        ChatRoomViewModel vm = new ChatRoomViewModel(new SavedStateHandle(Map.of("conversationId", "c1")), r, mock(ContactsRepository.class));
        vm.markVisibleRead(102, false, false); // Đang PAUSED.
        vm.markVisibleRead(102, true, true);   // Đã rời nhóm.
        verify(r, never()).markConversationRead(anyString(), anyLong());
        vm.markVisibleRead(102, true, false);
        vm.markVisibleRead(101, true, false);  // Cuộn lên: không gửi mốc thấp hơn.
        vm.markVisibleRead(102, true, false);  // Layout lặp: không gửi trùng.
        verify(r, times(1)).markConversationRead("c1", 102);
    }

    @Test public void deepLinkPolicyErrorAndFailedMessageShowBanner() {
        ChatRepository r = repo();
        when(r.openOrCreateDirect("peer")).thenReturn(new MutableLiveData<>(ChatResult.error("BLOCKED")));
        ChatRoomViewModel vm = new ChatRoomViewModel(new SavedStateHandle(Map.of("peerUserId", "peer")), r, mock(ContactsRepository.class));
        assertEquals("BLOCKED", ChatRoomViewModel.policyBanner(vm.openError.getValue(), null, "me"));

        MessageEntity failed = msg("me", "TEXT", "FAILED");
        failed.setErrorCode("CONTACT_REQUIRED");
        assertEquals("CONTACT_REQUIRED", ChatRoomViewModel.policyBanner(null, List.of(failed), "me"));
        // Gửi thành công một tin sau đó thì biểu ngữ biến mất.
        assertNull(ChatRoomViewModel.policyBanner(null, List.of(failed, msg("me", "TEXT", "SENT")), "me"));
    }

    @Test public void contactRequiredBannerSendsFriendRequestOnce() {
        ContactsRepository contacts = mock(ContactsRepository.class);
        when(contacts.act("send", "peer", null)).thenReturn(new MutableLiveData<>(
                com.utechat.data.repository.ContactsResult.ok(true)));
        ChatRoomViewModel vm = new ChatRoomViewModel(new SavedStateHandle(Map.of("conversationId", "c1")), repo(), contacts);
        String peer = ChatRoomViewModel.peerOf(null, List.of(member("me", "MEMBER", false), member("peer", "MEMBER", false)), "me");
        vm.sendFriendRequest(peer);
        vm.sendFriendRequest(peer); // Bấm lại sau khi đã gửi: không gửi lời mời thứ hai.
        assertTrue(vm.requestSent.getValue());
        verify(contacts, times(1)).act("send", "peer", null);
    }

    @Test public void leftMemberIsReadOnly() {
        ConversationMemberEntity me = member("me", "MEMBER", true);
        assertTrue(ChatRoomViewModel.isReadOnly(List.of(me), "me"));
        assertFalse(ChatRoomViewModel.isReadOnly(List.of(member("me", "MEMBER", false)), "me"));
    }

    @Test public void groupCreateNeedsTitleAndTwoToFortyNineFriends() {
        assertEquals(R.string.group_name_error, GroupCreateViewModel.validate("  ", 3));
        assertEquals(R.string.group_name_error, GroupCreateViewModel.validate("x".repeat(51), 3));
        assertEquals(R.string.group_min_members, GroupCreateViewModel.validate("Đồ án", 1));
        assertEquals(R.string.chat_error_group_full, GroupCreateViewModel.validate("Đồ án", 50));
        assertEquals(0, GroupCreateViewModel.validate("Đồ án", 49));
    }

    @Test public void soleAdminMustPickSuccessorOnlyWhenOthersRemain() {
        List<ConversationMemberEntity> sole = List.of(member("me", "ADMIN", false), member("an", "MEMBER", false));
        assertTrue(GroupInfoViewModel.needsSuccessor(sole, "me"));
        List<ConversationMemberEntity> twoAdmins = List.of(member("me", "ADMIN", false), member("an", "ADMIN", false));
        assertFalse(GroupInfoViewModel.needsSuccessor(twoAdmins, "me"));
        List<ConversationMemberEntity> last = List.of(member("me", "ADMIN", false), member("an", "MEMBER", true));
        assertFalse(GroupInfoViewModel.needsSuccessor(last, "me"));
    }

    @Test public void messageAdapterMapsAllSixViewTypesAndKeepsMetadata() {
        assertEquals(MessageAdapter.TYPE_SYSTEM, MessageAdapter.viewType(msg("x", "SYSTEM", "SENT"), "me"));
        assertEquals(MessageAdapter.TYPE_TEXT_OUT, MessageAdapter.viewType(msg("me", "TEXT", "SENT"), "me"));
        assertEquals(MessageAdapter.TYPE_TEXT_IN, MessageAdapter.viewType(msg("an", "TEXT", "SENT"), "me"));
        for (String t : List.of("IMAGE", "AUDIO", "VIDEO", "FILE", "LOCATION", "CALL")) {
            MessageEntity in = msg("an", t, "SENT");
            in.setAttachmentJson("{\"fileName\":\"a.docx\"}");
            assertEquals(MessageAdapter.NON_TEXT_SUMMARY_IN, MessageAdapter.viewType(in, "me"));
            assertEquals(MessageAdapter.NON_TEXT_SUMMARY_OUT, MessageAdapter.viewType(msg("me", t, "SENT"), "me"));
            assertEquals(t, in.getType()); // Không hạ cấp loại tin.
            assertEquals("{\"fileName\":\"a.docx\"}", in.getAttachmentJson());
        }
        assertEquals(MessageAdapter.UNKNOWN_FALLBACK, MessageAdapter.viewType(msg("an", "FUTURE_STICKER", "SENT"), "me"));
        assertEquals("a.docx", MessageAdapter.summaryMeta("FILE", "{\"fileName\":\"a.docx\"}"));
        assertEquals("1:05", MessageAdapter.summaryMeta("AUDIO", "{\"durationMs\":65000}"));
        assertEquals("10.7626, 106.6602", MessageAdapter.summaryMeta("LOCATION", "{\"latitude\":10.76262,\"longitude\":106.66017}"));
        assertNull(MessageAdapter.summaryMeta("AUDIO", "{\"durationMs\":\"abc\"}"));
        assertNull(MessageAdapter.summaryMeta("FILE", "not json"));
    }

    @Test public void translationSelectionPersistsAcrossRotationViaSavedStateHandleAndHidesCleanly() {
        ChatRepository r = repo();
        MessageTranslationManager translator = mock(MessageTranslationManager.class);
        doAnswer(inv -> {
            MessageTranslationManager.Callback cb = inv.getArgument(3);
            cb.onUpdate(MessageTranslationManager.TranslationUpdate.translated("Xin chào", "vi"));
            return null;
        }).when(translator).translateMessage(any(MessageEntity.class), eq("vi"), anyBoolean(), any());

        SavedStateHandle state = new SavedStateHandle(Map.of("conversationId", "c1"));
        ChatRoomViewModel vm = new ChatRoomViewModel(
                state, r, mock(ContactsRepository.class), translator, null, null, null);

        MessageEntity m = msg("an", "TEXT", "SENT");
        m.setClientId("cid-trans-1");
        m.setText("Hello");

        vm.requestTranslate(m, "vi", false);
        Map<String, MessageAdapter.TranslationUiEntry> current = vm.getTranslations().getValue();
        assertNotNull(current);
        assertTrue(vm.hasActiveTranslation("cid-trans-1"));
        assertEquals("Xin chào", current.get("cid-trans-1").translatedText);

        // SavedStateHandle chỉ giữ ánh xạ nhẹ clientId -> targetLang, không nhồi văn bản dịch vào Binder parcel.
        assertNull(state.get("activeTranslationTexts"));

        // Xoay màn hình: tạo lại ViewModel với cùng SavedStateHandle rồi nạp lại từ Room cache (ADR-021).
        ChatRoomViewModel rotated = new ChatRoomViewModel(
                state, r, mock(ContactsRepository.class), translator, null, null, null);
        rotated.rehydrateSavedTranslations(List.of(m));
        assertTrue(rotated.hasActiveTranslation("cid-trans-1"));
        assertEquals("Xin chào", rotated.getTranslations().getValue().get("cid-trans-1").translatedText);

        // Ẩn bản dịch xóa sạch cả LiveData lẫn SavedStateHandle (D-14).
        rotated.hideTranslation("cid-trans-1");
        assertFalse(rotated.hasActiveTranslation("cid-trans-1"));
        assertTrue(rotated.getTranslations().getValue().isEmpty());

        ChatRoomViewModel afterHide = new ChatRoomViewModel(
                state, r, mock(ContactsRepository.class), translator, null, null, null);
        afterHide.rehydrateSavedTranslations(List.of(m));
        assertFalse(afterHide.hasActiveTranslation("cid-trans-1"));
    }

    @Test public void hideTranslationInvalidatesInFlightTranslationCallback() {
        ChatRepository r = repo();
        MessageTranslationManager translator = mock(MessageTranslationManager.class);
        MessageTranslationManager.Callback[] captured = new MessageTranslationManager.Callback[1];
        doAnswer(inv -> {
            captured[0] = inv.getArgument(3);
            captured[0].onUpdate(MessageTranslationManager.TranslationUpdate.downloadingModel("vi"));
            return null;
        }).when(translator).translateMessage(any(MessageEntity.class), eq("vi"), anyBoolean(), any());

        SavedStateHandle state = new SavedStateHandle(Map.of("conversationId", "c1"));
        ChatRoomViewModel vm = new ChatRoomViewModel(
                state, r, mock(ContactsRepository.class), translator, null, null, null);

        MessageEntity m = msg("an", "TEXT", "SENT");
        m.setClientId("cid-race-1");
        m.setText("Good evening");

        vm.requestTranslate(m, "vi", false);
        assertTrue(vm.getTranslations().getValue().get("cid-race-1").downloading);

        // Người dùng bấm Ẩn trong khi model đang tải -> callback cũ về trễ phải bị bỏ qua hoàn toàn.
        vm.hideTranslation("cid-race-1");
        captured[0].onUpdate(MessageTranslationManager.TranslationUpdate.translated("Chào buổi tối", "vi"));
        assertFalse(vm.hasActiveTranslation("cid-race-1"));
        assertTrue(vm.getTranslations().getValue().isEmpty());
    }

    @Test public void enqueueMediaAndLocationDelegateToRepository() {
        ChatRepository r = repo();
        SavedStateHandle state = new SavedStateHandle(Map.of("conversationId", "c1"));
        ChatRoomViewModel vm = new ChatRoomViewModel(state, r, mock(ContactsRepository.class));

        MediaPreparationHelper.PreparedMedia media = new MediaPreparationHelper.PreparedMedia(
                "cid-media-1", "IMAGE", "/tmp/cid-media-1.jpg", "image/jpeg", 2048L, "photo.jpg", 800, 600, null);
        vm.enqueuePreparedMedia(media, "Ảnh lớp học");
        vm.enqueueLocation(10.8506, 106.7719);

        verify(r, times(1)).enqueueMediaMessage("c1", media, "Ảnh lớp học");
        verify(r, times(1)).enqueueLocationMessage("c1", 10.8506, 106.7719);
        verify(r, times(2)).sendTypingStop("c1");
    }

    @Test
    public void vietnameseTextOnlyOffersEnglishTranslation() {
        MessageEntity message = new MessageEntity();
        message.setType("TEXT");
        for (String vietnamese : new String[] {"Hẹn gặp bạn", "xin chào", "ĐI HỌC", "ho\u0323c"}) {
            message.setText(vietnamese);
            var actions = MessageActionBottomSheet.computeVisibility(message, "me", false, false, false, 0);
            assertFalse(vietnamese, actions.showTranslateVi);
            assertTrue(vietnamese, actions.showTranslateEn);
        }
        for (String other : new String[] {"See you at the café", "ok"}) {
            message.setText(other);
            var actions = MessageActionBottomSheet.computeVisibility(message, "me", false, false, false, 0);
            assertTrue(other, actions.showTranslateVi && actions.showTranslateEn);
        }
    }

    @Test public void messageActionVisibilityRespectsSenderTimeTypeAndMembership() {
        long now = 200_000_000L;
        MessageEntity message = msg("me", "TEXT", "SENT");
        message.setServerId(20L);
        message.setText("Hello");
        message.setCreatedAt(now - 10_000L);
        var allowed = MessageActionBottomSheet.computeVisibility(message, "me", false, false, false, now);
        assertTrue(allowed.showEmojiBar && allowed.showTranslateVi && allowed.showTranslateEn
                && allowed.showRecall && allowed.showDeleteForMe);
        assertFalse(MessageActionBottomSheet.computeVisibility(message, "peer", false, false, false, now)
                .showRecall);
        for (boolean left : new boolean[]{true, false}) {
            var readOnly = MessageActionBottomSheet.computeVisibility(message, "me", left, !left, false, now);
            assertFalse(readOnly.showRecall || readOnly.showEmojiBar);
            assertTrue(readOnly.showDeleteForMe);
        }
        message.setCreatedAt(now - 86_400_000L);
        assertFalse(MessageActionBottomSheet.computeVisibility(message, "me", false, false, false, now)
                .showRecall);
        message.setCreatedAt(now - 10_000L);
        for (String type : List.of("SYSTEM", "CALL")) {
            message.setType(type);
            var special = MessageActionBottomSheet.computeVisibility(message, "me", false, false, false, now);
            assertFalse(special.showRecall || special.showTranslateVi || special.showTranslateEn);
            assertEquals("CALL".equals(type), special.showEmojiBar);
        }
        message.setType("TEXT");
        message.setRecalledAt(now);
        var recalled = MessageActionBottomSheet.computeVisibility(message, "me", false, false, false, now);
        assertFalse(recalled.showRecall || recalled.showEmojiBar || recalled.showTranslateVi);
        assertTrue(recalled.showDeleteForMe);
        message.setServerId(null);
        assertFalse(MessageActionBottomSheet.computeVisibility(message, "me", false, false, false, now)
                .showDeleteForMe);
    }

    @Test public void stickerAndRecalledRowsUseDedicatedPreviewAndViewTypes() {
        MessageEntity outgoing = msg("me", "STICKER", "SENT");
        MessageEntity incoming = msg("peer", "STICKER", "SENT");
        assertEquals(MessageAdapter.TYPE_STICKER_OUT, MessageAdapter.viewType(outgoing, "me"));
        assertEquals(MessageAdapter.TYPE_STICKER_IN, MessageAdapter.viewType(incoming, "me"));
        incoming.setRecalledAt(1000L);
        assertEquals(MessageAdapter.TYPE_TEXT_IN, MessageAdapter.viewType(incoming, "me"));
        assertEquals(String.valueOf(R.string.chat_type_sticker), SystemMessageFormatter.preview(
                (id, args) -> String.valueOf(id), "STICKER", null, null, "peer", false, Map.of(), "me", null));
        assertEquals(String.valueOf(R.string.chat_message_recalled), SystemMessageFormatter.preview(
                (id, args) -> String.valueOf(id), "IMAGE", null, null, "peer", false, Map.of(), "me", 1000L));
        assertEquals(R.string.chat_error_recall_expired, ChatErrors.message("RECALL_EXPIRED"));
    }

    @Test public void phase7ViewModelGroupsReactionsAndSurfacesOfflineNotice() {
        ChatRepository repository = repo();
        when(repository.observeReactions("c1")).thenReturn(new MutableLiveData<>(List.of(
                new MessageReactionEntity(20L, "me", "👍", 110L),
                new MessageReactionEntity(20L, "peer", "❤️", 120L),
                new MessageReactionEntity(21L, "peer", "👍", 130L))));
        when(repository.recallMessage("c1", 20L)).thenReturn(new MutableLiveData<>(ChatResult.error("NETWORK")));
        when(repository.deleteMessageForMe("c1", 20L)).thenReturn(new MutableLiveData<>(ChatResult.error("NETWORK")));
        when(repository.toggleReaction("c1", 20L, "👍")).thenReturn(new MutableLiveData<>(ChatResult.error("NETWORK")));
        ChatRoomViewModel vm = new ChatRoomViewModel(
                new SavedStateHandle(Map.of("conversationId", "c1")), repository, mock(ContactsRepository.class));
        vm.observeReactionsMap().observeForever(reactions -> {});
        Map<Long, List<MessageReactionEntity>> grouped = vm.observeReactionsMap().getValue();
        assertNotNull(grouped);
        assertEquals(2, grouped.get(20L).size());
        assertEquals(1, grouped.get(21L).size());

        MessageEntity message = msg("me", "TEXT", "SENT");
        message.setServerId(20L);
        for (Runnable action : List.<Runnable>of(() -> vm.recallMessage(message),
                () -> vm.deleteMessageForMe(message), () -> vm.toggleReaction(message, "👍"))) {
            vm.notice.setValue(null);
            action.run();
            assertEquals(Integer.valueOf(R.string.chat_action_requires_network), vm.notice.getValue());
        }
        StickerEntity sticker = new StickerEntity();
        vm.sendSticker(sticker);
        verify(repository).enqueueStickerMessage("c1", sticker);
    }

    private static MessageEntity msg(String sender, String type, String status) {
        MessageEntity m = new MessageEntity();
        m.setSenderId(sender); m.setType(type); m.setStatus(status);
        return m;
    }

    private static ConversationMemberEntity member(String id, String role, boolean left) {
        ConversationMemberEntity m = new ConversationMemberEntity();
        m.setUserId(id); m.setRole(role); m.setLeft(left);
        return m;
    }
}
