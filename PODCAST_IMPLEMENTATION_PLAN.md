# Podcast Subscription Support Implementation Plan

## Overview

This plan outlines the implementation of comprehensive podcast subscription support in RSSOwlnix. Existing foundation includes:
- Basic iTunes podcast namespace parsing (PodcastNamespaceHandler)
- Enclosure handling as attachments (already in RSS/Atom interpreters)
- Media namespace support for multimedia content

## Status: COMPLETED PHASE 1 & 2

### Phase 1: Data Model Extensions ✅ DONE

**File: `org.rssowl.core/src/org/rssowl/core/persist/IFeed.java`**

Added new field constants:
- `EXPLICIT_CONTENT` (18) - Whether content is explicit
- `PODCAST_COMPLETED` (19) - Whether podcast is complete
- `PODCAST_WEBSITE` (20) - Podcast website URL

Added getter/setter methods:
- `isExplicitContent()` / `setExplicitContent(boolean)`
- `isPodcastCompleted()` / `setPodcastCompleted(boolean)`
- `getPodcastWebsite()` / `setPodcastWebsite(URI)`

**File: `org.rssowl.core/src/org/rssowl/core/internal/persist/Feed.java`**

Added fields:
- `fExplicitContent` (boolean)
- `fPodcastCompleted` (boolean)
- `fPodcastWebsite` (String)

Implemented all getter/setter methods for the new fields.

Updated `merge()`, `simpleFieldsEqual()`, and `isIdentical()` methods to include podcast fields.

### Phase 2: Enhanced Podcast Namespace Handler ✅ DONE

**File: `org.rssowl.core/src/org/rssowl/core/internal/interpreter/PodcastNamespaceHandler.java`**

Enhanced the handler to process iTunes Podcast namespace elements:
- `itunes:author` - Author of the podcast
- `itunes:subtitle` - Short description (1-4 sentences)
- `itunes:summary` - Detailed description
- `itunes:owner/name` - Owner name
- `itunes:owner/email` - Owner email
- `itunes:image` - Podcast image (with href attribute support)
- `itunes:category` - Category with text and idv attributes
- `itunes:explicit` - Explicit content flag (yes/no/clean)
- `itunes:complete` - Whether shown is complete (yes/no)
- `itunes:block` - Whether feed should be blocked
- `itunes:type` - Podcast type (episodic/serial) - stored as property
- `itunes:keywords` - Comma-separated keywords - stored as property

### Phase 3: Testing ✅ DONE

**File: `org.rssowl.core/tests/data/interpreter/feed_podcast.xml`**

Created a sample podcast RSS feed with iTunes namespace for testing.

**File: `org.rssowl.core.tests/src/org/rssowl/core/tests/interpreter/InterpreterTest.java`**

Added `testPodcast()` test method that verifies:
- Basic RSS fields parsing
- Podcast-specific fields from iTunes namespace
- Explicit content flag
- Podcast completion status
- Podcast website/image
- Categories with iTunes attributes
- Author from itunes:author element
- Properties for itunes:type and itunes:keywords
- Episodes (news items) with enclosures

### Phase 4: Inline Playback ✅ DONE

Podcast audio/video enclosures are rendered as inline HTML5 players directly in
the news detail view — no download required.

**File: `org.rssowl.ui/src/org/rssowl/ui/internal/editors/feed/NewsBrowserLabelProvider.java`**
- Added `renderMediaEnclosures(INews)` (public static) that detects audio (`audio/*`
  or common audio file extensions) and video (`video/*` or extensions) attachments,
  resolves relative URLs against the news base/feed link, and emits `<audio controls>`
  / `<video controls>` markup using the existing `rssowl-video` CSS class.
- The initial news HTML now prepends these players inside the content div.

**File: `org.rssowl.ui/src/org/rssowl/ui/internal/editors/feed/NewsBrowserViewer.java`**
- `fillNewsContent` (expand) and `showTransformation` (full-content) prepend the
  same players so they survive the `CONTENT.innerHTML` replacements. Collapsing
  still clears content as before.

## Future Enhancements (Not Implemented)

### Phase 4b: UI Enhancements (Future)
- Podcast feed preference page
- Auto-download episodes setting
- Storage location for downloaded episodes
- Episode retention policy
- Playback notifications

### Phase 5: Additional Features (Future)
- Episode-specific metadata (duration, season, episode number)
- Download queue management
- Playback progress tracking
- OPML export/import enhancements for podcasts

## Technical Details

### iTunes Podcast Namespace Reference

```
Namespace: http://www.itunes.com/dtds/podcast-1.0.dtd
Prefix: itunes
```

Key elements handled:
- `itunes:author` - Author name
- `itunes:subtitle` - Short description
- `itunes:summary` - Detailed description
- `itunes:owner/name` - Owner name
- `itunes:owner/email` - Owner email
- `itunes:image` - Image URL (href attribute)
- `itunes:category` - Category (text attribute with optional idv)
- `itunes:explicit` - yes/no/clean
- `itunes:complete` - yes/no
- `itunes:block` - yes/no
- `itunes:type` - episodic/serial
- `itunes:keywords` - Comma-separated keywords

## Implementation Notes

1. **Podcast episodes are already handled as news items with attachments** - The existing enclosure parsing in RSSInterpreter and AtomInterpreter handles podcast episode downloads correctly.

2. **New fields are persistent** - The podcast metadata fields (explicit content, completed, website) are stored in the database and synced across sessions.

3. **Properties storage** - iTunes-specific fields that don't have direct equivalents in the core model (type, keywords) are stored as feed properties using keys like `itunes.type` and `itunes.keywords`.

4. **Backward compatibility** - New fields have default values (false for booleans, null/empty for strings) so existing feeds continue to work without changes.