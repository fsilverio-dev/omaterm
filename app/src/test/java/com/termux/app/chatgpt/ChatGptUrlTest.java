package com.termux.app.chatgpt;

import org.junit.Assert;
import org.junit.Test;

public class ChatGptUrlTest {

    private static final String ID = "00000000-0000-4000-8000-000000000001";

    @Test
    public void testConversations() {
        String url = "https://chatgpt.com/c/" + ID;
        Assert.assertEquals(url, ChatGptUrl.parseConversation(url));
        Assert.assertEquals(url, ChatGptUrl.parseConversation("  HTTPS://ChatGPT.com/c/" + ID + "/\n"));
        Assert.assertEquals("The query can contain a prompt", url,
            ChatGptUrl.parseConversation(url + "?q=hello&model=x#part"));

        for (String gpt : new String[]{"g-p-0123abcd-my-project", "g-0123abcd-my-gpt"}) {
            String gptUrl = "https://chatgpt.com/g/" + gpt + "/c/" + ID;
            Assert.assertEquals(gptUrl, ChatGptUrl.parseConversation(gptUrl));
        }
    }

    @Test
    public void testProjects() {
        for (String path : new String[]{"/g/g-p-0123abcd/project", "/g/g-p-0123abcd-my-project/project", "/g/g-p-0123abcd"})
            Assert.assertEquals("https://chatgpt.com" + path, ChatGptUrl.parseProject("https://chatgpt.com" + path + "?tab=chats"));
        Assert.assertNull("Not a project", ChatGptUrl.parseProject("https://chatgpt.com/g/g-0123abcd"));
    }

    @Test
    public void testKindsAreNotMixed() {
        Assert.assertNull(ChatGptUrl.parseProject("https://chatgpt.com/c/" + ID));
        Assert.assertNull(ChatGptUrl.parseConversation("https://chatgpt.com/g/g-p-0123abcd/project"));
    }

    @Test
    public void testRejected() {
        String[] urls = {
            null, "", "chatgpt.com/c/" + ID,
            // Schemes.
            "http://chatgpt.com/c/" + ID, "javascript:alert(1)//https://chatgpt.com/c/" + ID, "file:///c/" + ID,
            "intent://chatgpt.com/c/" + ID + "#Intent;scheme=https;end",
            // Hosts.
            "https://www.chatgpt.com/c/" + ID, "https://chatgpt.com.example.com/c/" + ID,
            "https://evilchatgpt.com/c/" + ID, "https://chatgptxcom/c/" + ID, "https://chatgpt.com./c/" + ID,
            "https://chat.openai.com/c/" + ID, "https://ch\u0430tgpt.com/c/" + ID, "https:///chatgpt.com/c/" + ID,
            // User information and ports.
            "https://chatgpt.com@example.com/c/" + ID, "https://user:password@chatgpt.com/c/" + ID,
            "https://chatgpt.com:8443/c/" + ID, "https://chatgpt.com\\@example.com/c/" + ID,
            // Public links and other pages.
            "https://chatgpt.com/share/" + ID, "https://chatgpt.com/share/e/" + ID,
            "https://chatgpt.com/g/g-p-0123abcd/shared/c/" + ID, "https://chatgpt.com/", "https://chatgpt.com/?q=hello",
            // Unusual paths.
            "https://chatgpt.com/c/../share/" + ID, "https://chatgpt.com/c/%2e%2e/share/" + ID,
            "https://chatgpt.com//c/" + ID, "https://chatgpt.com/c/" + ID + "/share", "https://chatgpt.com/c/",
            "https://chatgpt.com/c/" + ID + " https://example.com", "https://chatgpt.com/c/" + ID + "\n/x"
        };
        for (String url : urls) {
            Assert.assertNull(url, ChatGptUrl.parseConversation(url));
            Assert.assertNull(url, ChatGptUrl.parseProject(url));
        }
    }

}
