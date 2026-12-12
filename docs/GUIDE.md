# Rysen Stays: user and admin guide

A walk-through of everything you can do in the app. It uses the local setup from the
[README](../README.md), where the website is at http://localhost:4200.

## 1. Accounts

| Role | Who it is for | How to get one |
|---|---|---|
| **Guest** | Anyone booking a stay | Create it yourself at `/register`. There is no shared guest login. |
| **Admin** | Staff who manage rooms and bookings | Seeded on first start: `admin@resort.local` / `Admin@12345` (change it, see [SECURITY.md](../SECURITY.md)). |

The sign-in page has **Guest** and **Admin** tabs. In demo mode the Admin tab shows these details with a
"Fill in these details" button.

## 2. As a guest

1. **Find a stay.** Use the search bar at the top of any page (type of stay, dates, guests), the search on the home page, or open **Stays**. Filter by type, guests and price, and sort the list.
2. **Look closely.** Open a stay and click any photo to open the viewer (arrow keys to move, Esc to close).
3. **Check dates.** Pick check-in and check-out. The page says straight away whether the room is free and shows the total.
4. **Reserve.** Click **Reserve**. If you are not signed in you are taken to sign in and brought back. The room is held for **15 minutes**.
5. **Pay.** On the payment page use a test card (no real money moves):

   | Card | Result |
   |---|---|
   | `4242 4242 4242 4242` | Approved |
   | `4000 0000 0000 0002` | Declined |
   | `4000 0000 0000 9995` | Insufficient funds |

   Use any future expiry date and any 3-digit security code.
6. **Confirmation.** You get a booking reference on screen and an email. Open the test mailbox at http://localhost:8025 to read it.
7. **Manage trips.** **My trips** lists Upcoming, Past and Cancelled stays. You can add a stay to your calendar, see its history, or cancel it.
8. **Save for later.** The heart on any stay adds it to **Saved** (kept in your browser).
9. **Extra security.** Under **Account and security** turn on a sign-in code. After that, signing in asks for a 6-digit code sent by email (find it in the test mailbox).

If you do not pay within 15 minutes the booking is cancelled automatically and the room is released.

## 3. As an admin

Sign in on the **Admin** tab. You land on the admin area. Use the **Admin** link in the top menu to return to it from the guest site.

- **Overview.** Confirmed bookings, awaiting payment, cancelled, confirmed revenue, rooms occupied tonight, arrivals in the next 7 days, and a 14-day bookings chart.
- **Bookings.** Search by guest, reference or room, filter by status, open a booking's history, and cancel a booking.
- **Rooms.** Add a room, edit its type, price, capacity and description, set **Amenities** (comma separated) and **Photos** (upload up to 5 per room; the first is the cover, and **Make cover** moves another photo to the front), hide a room from sale, and put it back on sale.

**Adding photos to a room:** paste up to five web addresses (https) or site paths such as `/images/rooms/villa-1.jpg`,
separated by commas. The first is the cover. Rooms with several photos get the photo grid and viewer on their page.

## 4. Things worth trying

- Book the same room for overlapping dates from two accounts. The second attempt is refused. The database itself prevents double booking.
- Reserve and leave the payment page open for 15 minutes to watch the hold expire.
- Pay with the declined card, then try again with the approved one.
- Sign in as a guest and open `/admin`. You are turned away.

## 5. Where things are

| What | Address |
|---|---|
| Website | http://localhost:4200 |
| Test emails (Mailpit) | http://localhost:8025 |
| Service registry (Eureka) | http://localhost:8761 |
| API gateway | http://localhost:8080 |
| Message broker UI (RabbitMQ) | http://localhost:15672 (`resort` / `resort`) |
