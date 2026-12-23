// Chatbot FAQ. Keep the same keys as faq/ko.js (npm run check:i18n).
export default {
  find: {
    title: 'Finding items',
    items: {
      service: {
        q: 'What is BILIM?',
        a: 'BILIM is a service for borrowing and returning shared items. Find an item, borrow it right away, and request a return when you are done.',
      },
      search: {
        q: 'How do I find an item?',
        a: 'In “Items”, search by part of a name or code. Choose a category first, as changing it clears your search. You can also filter by availability.',
      },
      categories: {
        q: 'What categories are there?',
        a: 'Filming gear, Computers, Audio & presentation, Chargers & cables, Tools, Stationery, Daily items, Leisure and Other.',
      },
      statuses: {
        q: 'What do “Available”, “On loan” and “Under repair” mean?',
        a: '“Available” items can be borrowed now. “On loan” items have been borrowed by someone, and “Under repair” items are being fixed and cannot be borrowed.',
      },
      missing: {
        q: 'I cannot find the item I want.',
        a: 'Try a shorter search word, or set category and availability to “All”. Lost or retired items are not listed.',
      },
      guide: {
        q: 'Where can I see what is included and what to be careful about?',
        a: 'Open an item in “Items” to see its description and photos.',
      },
      reserve: {
        q: 'Can I reserve an item someone else has borrowed?',
        a: 'There is no reservation or waiting list. You can borrow the item once its return is complete and it changes to “Available”.',
      },
    },
  },
  rental: {
    title: 'Borrowing',
    items: {
      how: {
        q: 'How do I borrow an item?',
        a: 'Choose a loan period on the item details page and borrow it. Only “Available” items can be borrowed.',
      },
      approval: {
        q: 'Do I have to wait for admin approval?',
        a: 'No. You can borrow right away without approval.',
      },
      days: {
        q: 'How many days can I borrow an item?',
        a: 'Every item can be borrowed for 1 to 7 days.',
      },
      due: {
        q: 'How is the due time calculated?',
        a: 'Each day counts as 24 hours from the moment you confirm the loan. If you borrow for 2 days at 3 PM on Monday, it is due at 3 PM on Wednesday.',
      },
      weekend: {
        q: 'Are weekends and holidays excluded?',
        a: 'No. Each day counts as 24 hours, whatever day of the week it is.',
      },
      when: {
        q: 'When should I confirm the loan?',
        a: 'The loan period starts the moment you confirm, so it is best to confirm when you receive the item.',
      },
      extend: {
        q: 'Can I extend the loan period?',
        a: 'The period cannot be extended or changed after you borrow. Please choose as many days as you need at the start.',
      },
      count: {
        q: 'How many items can I borrow at once?',
        a: 'There is no limit on the number of items, except that each member can borrow only one timed-release item at a time.',
      },
      timed: {
        q: 'How do I borrow a timed-release item?',
        a: 'Apply on the item details page once it opens. Applications are taken in order, and the first member in line gets the item. Your place is kept even if you close the page.',
      },
      cancel: {
        q: 'Can I cancel a loan?',
        a: 'Loans cannot be cancelled. If you borrowed something by mistake, request a return in “My loans”.',
      },
      blocked: {
        q: 'Why can I not borrow an item?',
        a: 'The item is “On loan” or “Under repair”, you have an overdue item, or your account is suspended. You can check for overdue items and suspension in “My account”.',
      },
      again: {
        q: 'When can a returned item be borrowed again?',
        a: 'After an admin has checked the item and it changes to “Available”.',
      },
      pickup: {
        q: 'Where do I pick up an item?',
        a: 'The service does not show a pickup location. Please ask an admin.',
      },
      mine: {
        q: 'Where can I see the items I borrowed?',
        a: '“My loans” shows the items you borrowed and when they are due.',
      },
    },
  },
  return: {
    title: 'Returning',
    items: {
      how: {
        q: 'How do I return an item?',
        a: 'Bring back the item with all its parts, then find it in “My loans” and request a return. The return is complete once an admin has checked the item.',
      },
      onlyRequest: {
        q: 'Is the return complete once I request it?',
        a: 'No. An admin has to check the item before the return is complete. Until then, the loan continues.',
      },
      slowCheck: {
        q: 'Will I be overdue if the admin takes a while to check?',
        a: 'If you requested the return by the due time, you are not overdue, however long the check takes.',
      },
      early: {
        q: 'Can I return an item early?',
        a: 'Yes. You can request a return at any time before the due time.',
      },
      place: {
        q: 'Where do I return items?',
        a: 'The service does not show a return location. Please ask an admin.',
      },
      message: {
        q: 'Do I have to write anything when I return an item?',
        a: 'The message is optional. Please write one if something is wrong with the item.',
      },
      cancel: {
        q: 'Can I cancel a return request?',
        a: 'Before an admin processes your request, select Cancel return request in your current rentals and confirm. The deadline stays the same. If it has passed, the rental becomes overdue immediately.',
      },
      finished: {
        q: 'How do I know the return is complete?',
        a: 'The return is complete when the status changes to “Returned” in “My loans”.',
      },
    },
  },
  overdue: {
    title: 'Overdue items',
    items: {
      when: {
        q: 'When does an item become overdue?',
        a: 'An item is overdue if you have not requested a return by the due time. A request made exactly at the due time is still on time.',
      },
      effect: {
        q: 'What happens if I am overdue?',
        a: 'You cannot borrow new items. You can still view the items you have borrowed and request returns.',
      },
      fee: {
        q: 'Are there late fees or penalty points?',
        a: 'The service has no late fees or penalty points.',
      },
      late: {
        q: 'The due time has passed. What should I do?',
        a: 'Request a return in “My loans” right away. The overdue time stops counting when you make the request.',
      },
      release: {
        q: 'When am I no longer overdue?',
        a: 'When an admin completes the return. If several items are overdue, all of them must be completed.',
      },
      check: {
        q: 'Where can I check if I am overdue?',
        a: 'In “My loans” and “My account”.',
      },
    },
  },
  damage: {
    title: 'Damage and loss',
    items: {
      broken: {
        q: 'The item is broken.',
        a: 'When you request the return, describe the problem in the message.',
      },
      lost: {
        q: 'I lost an item.',
        a: 'Please tell an admin right away. You cannot report a lost item on the website.',
      },
      found: {
        q: 'I found an item I had lost.',
        a: 'Please tell an admin first. If the item was marked as lost, you can request a return after an admin changes its status back.',
      },
      rejected: {
        q: 'My return request was rejected.',
        a: 'When an admin marks an item as lost, its pending return request is rejected. If you have the item, please tell an admin.',
      },
    },
  },
  account: {
    title: 'Account',
    items: {
      name: {
        q: 'Can I change my name?',
        a: 'Yes. You can change it in “My account”.',
      },
      email: {
        q: 'Can I change my email?',
        a: 'No. You use this email to log in, so it cannot be changed.',
      },
      password: {
        q: 'Where do I change my password?',
        a: 'In “My account”, after entering your current password. This logs you out on all devices, so please log in again with the new password. If you forgot your current password, log out and select “Forgot your password?” on the login screen.',
      },
      passwordRule: {
        q: 'What are the password rules?',
        a: 'Use 8 to 20 characters. Only English letters, numbers and symbols are allowed, and spaces are not.',
      },
      devices: {
        q: 'Can I log in on several devices?',
        a: 'Yes. You can use several devices at the same time.',
      },
      relogin: {
        q: 'Why am I asked to log in again?',
        a: 'A login lasts up to 7 days. You also need to log in again after changing your password.',
      },
      withdraw: {
        q: 'How do I close my account?',
        a: 'In “My account”, enter your current password and close the account. If you signed up with Google, choose that Google account instead. This cannot be undone, and your loan and return history will be kept.',
      },
      withdrawBlocked: {
        q: 'Why can I not close my account?',
        a: 'You cannot close your account until an admin has confirmed all your returns. Please try again after your returns are complete.',
      },
      rejoin: {
        q: 'Can I sign up again after closing my account?',
        a: 'You cannot sign up again with the email of a closed account.',
      },
      suspended: {
        q: 'What can I do while my account is suspended?',
        a: 'You cannot borrow new items, but you can still view items and request returns.',
      },
      display: {
        q: 'Where do I change the language or use dark mode?',
        a: 'Open “Display settings” at the top to change the theme or choose 한국어, English, 日本語 or 简体中文.',
      },
    },
  },
  chatbot: {
    title: 'Chatbot',
    items: {
      ability: {
        q: 'What can the chatbot do?',
        a: 'It explains how to use BILIM, tells you when your borrowed items are due, and suggests items for your situation.',
      },
      act: {
        q: 'Can the chatbot borrow an item for me?',
        a: 'No. You need to borrow and return items yourself on the website.',
      },
      myRentals: {
        q: 'Can the chatbot see my loans?',
        a: 'It can see the name, status and due time of items you currently have on loan. When you ask a question, these are sent to the external AI service with it. For completed returns, please check “My loans”.',
      },
      memory: {
        q: 'Does it remember what I said earlier?',
        a: 'The chatbot uses your last answered question and the order of the suggested items. Try “Pick just one of those.” Refreshing the page clears the conversation.',
      },
      limit: {
        q: 'How many questions can I ask per day?',
        a: 'Each member can ask 20 questions a day. Reading these FAQs does not count. On busy days, the chatbot may close earlier for everyone.',
      },
    },
  },
  contact: {
    title: 'Contact us',
    items: {
      email: {
        q: 'How do I contact BILIM support?',
        a: 'Email us at the address below.',
      },
    },
  },
}
