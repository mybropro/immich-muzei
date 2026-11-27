![app icon](https://github.com/user-attachments/assets/55bea361-6a4e-44a1-bf95-e8bed641b10a)

# Immich Muzei Plugin

A [Muzei](https://muzei.co/) plugin that displays photos from your [Immich](https://immich.app/) library as your Android wallpaper.

<img height="600" alt="immich-muzei-screenshot" src="https://github.com/user-attachments/assets/467b08e0-431f-474c-8285-04382e6b9da5" />



## Download

You can download the latest release from the [the releases page](https://github.com/abdusco/immich-muzei/releases/latest).


## Current features

- Connect to your Immich server using server URL and API key
- Browse and select albums to display
- Browse and select people (named faces) to display
- Browse and select tags to filter photos
- Filter photos by date range
- Show only favorited photos (optional)
- Exclude the 100 closest Smart Search matches to a phrase (for example, "bath or tub")
- Connect over plain `http://` too, e.g. a server reached over Tailscale or the LAN
- Automatically rotates through random photos from selected albums/people/tags
- "Open in Immich" action to view the current photo in your Immich instance
- "Add to favorites" action within Muzei UI and using an app shortcut.


### How albums and people combine

Immich ANDs different filter fields, so the plugin joins selected albums and selected people
with the search filter's `or`: a photo qualifies if it is in *any* selected album **or** shows
*any* selected person. Tags, "favorites only" and the date filter apply on top. Selecting
nothing means the whole library.

### Excluding photos by phrase

Under **Filters → Exclude photos matching**, enter a phrase and tap **Apply**. On each refresh
the plugin runs Immich Smart Search for that phrase with the same filters as the wallpaper
request, then leaves out those 100 photos. Both the Muzei source and the Immich Random folder
provider use it.

Smart Search must be enabled on the server. The matches are ranked, not exact: unrelated
photos can be left out, and matching photos beyond the first 100 can remain. If Smart Search
fails, no new photos are supplied. Clear the phrase to turn it off.

## Getting an API key to connect to Immich


1. Log into your Immich web instance.
2. Go to **Account Settings** by clicking on your profile picture in the top right corner.
3. Navigate to the **API Keys** section.
    <img height="400" alt="api keys" src="https://github.com/user-attachments/assets/637e8913-b7b7-441b-8d3f-646a776a9d63" />
4. Click on **New API Key** and give it a name and add all permissions. Your key stays on the device and is never sent to any third party.
    <img height="400" alt="immich_2" src="https://github.com/user-attachments/assets/11e1d89f-c824-42dc-906a-76e5c28f5dbc" />
5. Copy the generated API key and use it in the Immich Muzei plugin to connect to your server.
    <img height="300" alt="immich_3" src="https://github.com/user-attachments/assets/3304fbee-41e6-4761-a598-cb5976071156" />
