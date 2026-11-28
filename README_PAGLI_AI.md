# পাগলি এআই (Pagli AI) - Android Autonomous Voice & Bubble Agent

## যুক্ত করা সকল ফিচার ও ফাইলসমূহ:
1. **নাম ও লোগো:** সব জায়গা থেকে 'লিলি' নাম পরিবর্তন করে **পাগলি এআই (Pagli AI)** করা হয়েছে এবং আপনার দেওয়া লোগো (`pagli_logo.jpg`) ও ওয়ালপেপার ব্যাকগ্রাউন্ড (`pagli_wallpaper_bg.webp`) যুক্ত করা হয়েছে।
2. **১ ইঞ্চি ফ্লোটিং মেসেঞ্জার বাবুল ও হাঁটার অ্যানিমেশন (`PagliFloatingBubbleService.java`):**
   - স্ক্রিনের ওপর আপনার দেওয়া ক্যারেক্টারটি (`pagli_avatar_walking.png`) ১ ইঞ্চি সাইজে মানুষের মতো হাঁটবে এবং বাংলায় কথা বলার সময় ঠোঁট নাড়াবে।
   - ক্যারেক্টারটি চাপ দিয়ে ধরে রাখলে (Long Press/Drag) স্ক্রিনের মাঝখানে লাল রঙের **Close (✕)** বাটন আসবে, সেখানে টেনে নিলে বাবুলটি বন্ধ হয়ে যাবে।
3. **সম্পূর্ণ এক্সেসিবিলিটি কন্ট্রোল (`PagliAccessibilityService.java`):**
   - ভয়েস কমান্ডের মাধ্যমে হোম, ব্যাক, ট্যাপ এবং যেকোনো অ্যাপ নিয়ন্ত্রণ করার সুবিধা।
4. **৩টি ক্যাটালগ অনুযায়ী ব্যাকগ্রাউন্ড এজেন্ট:**
   - **Catalog 1 (`PagliCoreWebAgent.java`):** ব্যাকগ্রাউন্ডে চলে ওয়েবসাইট/ইন্টারনেট ঘেঁটে প্রয়োজনীয় তথ্য খুঁজে আনে।
   - **Catalog 2 (`OmniChannelRouterAgent.java` & `OmnichannelNotificationService.java`):** WhatsApp, Messenger, Instagram, LINE ও Telegram-এর মেসেজ হ্যান্ডেল করে।
   - **Catalog 3 (`AgentPerformanceMetrics.java`):** এজেন্টের কাজের গতি (Latency), নির্ভুলতা (Accuracy), সফলতার হার ও কনটেক্সট মেমোরি ট্র্যাক করে।
