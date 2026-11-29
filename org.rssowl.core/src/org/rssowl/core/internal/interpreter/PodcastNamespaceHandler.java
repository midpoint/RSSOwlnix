/*   **********************************************************************  **
 **   Copyright notice                                                       **
 **                                                                          **
 **   (c) 2005-2009 RSSOwl Development Team                                  **
 **   http://www.rssowl.org/                                                 **
 **                                                                          **
 **   All rights reserved                                                    **
 **                                                                          **
 **   This program and the accompanying materials are made available under   **
 **   the terms of the Eclipse Public License v1.0 which accompanies this    **
 **   distribution, and is available at:                                       **
 **   http://www.rssowl.org/legal/epl-v10.html                               **
 **                                                                          **
 **   A copy is found in the file epl-v10.html and important notices to the  **
 **   license from the team is found in the textfile LICENSE.txt distributed **
 **   in this package.                                                       **
 **                                                                          **
 **   This copyright notice MUST APPEAR in all copies of the file!           **
 **                                                                          **
 **   Contributors:                                                          **
 **     RSSOwl Development Team - initial API and implementation             **
 **                                                                          **
 **  **********************************************************************  */

package org.rssowl.core.internal.interpreter;

import org.jdom.Attribute;
import org.jdom.Element;
import org.rssowl.core.Owl;
import org.rssowl.core.interpreter.INamespaceHandler;
import org.rssowl.core.persist.ICategory;
import org.rssowl.core.persist.IEntity;
import org.rssowl.core.persist.IFeed;
import org.rssowl.core.persist.IImage;
import org.rssowl.core.persist.IModelFactory;
import org.rssowl.core.persist.IPersistable;
import org.rssowl.core.persist.IPerson;
import org.rssowl.core.util.URIUtils;

import java.net.URI;
import java.util.Iterator;
import java.util.List;

/**
 * Handler for the iTunes Podcast Namespace.
 * <p>
 * Namespace Prefix: itunes<br>
 * Namespace URI: http://www.itunes.com/dtds/podcast-1.0.dtd
 * </p>
 *
 * iTunes Podcast Elements supported:
 * <ul>
 * <li>itunes:author - Author of the podcast</li>
 * <li>itunes:subtitle - Short description (1-4 sentences)</li>
 * <li>itunes:summary - Detailed description</li>
 * <li>itunes:owner/name - Owner name</li>
 * <li>itunes:owner/email - Owner email</li>
 * <li>itunes:image - Podcast image</li>
 * <li>itunes:category - Category (text attribute)</li>
 * <li>itunes:explicit - Explicit content (yes/no/clean)</li>
 * <li>itunes:complete - Whether shown is complete (yes/no)</li>
 * <li>itunes:block - Whether feed should be blocked (yes/no)</li>
 * <li>itunes:type - Podcast type (episodic/serial)</li>
 * <li>itunes:keywords - Comma-separated keywords</li>
 * </ul>
 *
 * @author bpasero
 */
public class PodcastNamespaceHandler implements INamespaceHandler {

  /*
   * @see org.rssowl.core.interpreter.INamespaceHandler#processAttribute(org.jdom.Attribute,
   * org.rssowl.core.model.types.IExtendableType)
   */
  @Override
  public void processAttribute(Attribute attribute, IPersistable type) {
    /* No namespace attributes to process */
  }

  /*
   * @see org.rssowl.core.interpreter.INamespaceHandler#processElement(org.jdom.Element,
   * org.rssowl.core.model.types.IExtendableType)
   */
  @Override
  public void processElement(Element element, IPersistable type) {
    /* Contribution only valid for feeds */
    if (!(type instanceof IFeed))
      return;
    IFeed feed = (IFeed) type;

    String elementName = element.getName().toLowerCase();

    /* Author */
    if ("author".equals(elementName)) { //$NON-NLS-1$
      IPerson author = feed.getAuthor();
      if (author == null) {
        IModelFactory factory = Owl.getModelFactory();
        author = factory.createPerson(null, feed);
      }
      author.setName(element.getText());
    }

    /* Subtitle */
    else if ("subtitle".equals(elementName)) { //$NON-NLS-1$
      String currentDesc = feed.getDescription();
      String newDesc = element.getText();
      if (newDesc != null && newDesc.length() > 0) {
        if (currentDesc != null && currentDesc.length() > 0) {
          feed.setDescription(currentDesc + "\n\n" + newDesc); //$NON-NLS-1$
        } else {
          feed.setDescription(newDesc);
        }
      }
    }

    /* Summary */
    else if ("summary".equals(elementName)) { //$NON-NLS-1$
      feed.setDescription(element.getText());
    }

    /* Owner */
    else if ("owner".equals(elementName)) { //$NON-NLS-1$
      IModelFactory factory = Owl.getModelFactory();
      IPerson owner = factory.createPerson(null, feed);
      processOwner(element, owner);
    }

    /* Image */
    else if ("image".equals(elementName)) { //$NON-NLS-1$
      processImageElement(element, feed);
    }

    /* Category */
    else if ("category".equals(elementName)) { //$NON-NLS-1$
      processCategory(element, feed);
    }

    /* Explicit */
    else if ("explicit".equals(elementName)) { //$NON-NLS-1$
      String explicit = element.getText().toLowerCase();
      feed.setExplicitContent("yes".equals(explicit) || "true".equals(explicit)); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /* Complete */
    else if ("complete".equals(elementName)) { //$NON-NLS-1$
      String complete = element.getText().toLowerCase();
      feed.setPodcastCompleted("yes".equals(complete) || "true".equals(complete)); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /* Block */
    else if ("block".equals(elementName)) { //$NON-NLS-1$
      String block = element.getText().toLowerCase();
      // Block is not currently supported as a feed field, could be used for filtering
    }

    /* Type */
    else if ("type".equals(elementName)) { //$NON-NLS-1$
      // Store type in properties: "episodic" or "serial"
      String podcastType = element.getText().toLowerCase();
      if ("episodic".equals(podcastType) || "serial".equals(podcastType)) { //$NON-NLS-1$ //$NON-NLS-2$
        feed.setProperty("itunes.type", podcastType); //$NON-NLS-1$
      }
    }

    /* Keywords */
    else if ("keywords".equals(elementName)) { //$NON-NLS-1$
      feed.setProperty("itunes.keywords", element.getText()); //$NON-NLS-1$
    }
  }

  private void processOwner(Element ownerElement, IPerson owner) {
    List<?> children = ownerElement.getChildren();
    for (Iterator<?> iter = children.iterator(); iter.hasNext();) {
      Element child = (Element) iter.next();
      String name = child.getName().toLowerCase();

      if ("name".equals(name)) { //$NON-NLS-1$
        owner.setName(child.getText());
      } else if ("email".equals(name)) { //$NON-NLS-1$
        URI emailUri = URIUtils.createURI("mailto:" + child.getText()); //$NON-NLS-1$
        if (emailUri != null) {
          owner.setEmail(emailUri);
        }
      }
    }
  }

  private void processImageElement(Element element, IFeed feed) {
    String href = element.getAttributeValue("href"); //$NON-NLS-1$
    if (href == null) {
      href = element.getText();
    }

    if (href != null && href.length() > 0) {
      URI imageUri = URIUtils.createURI(href);
      if (imageUri != null) {
        IModelFactory factory = Owl.getModelFactory();
        IImage image = factory.createImage(feed);
        image.setLink(imageUri);
        feed.setImage(image);

        // Also store as podcast website image
        feed.setPodcastWebsite(imageUri);
      }
    }
  }

  private void processCategory(Element element, IFeed feed) {
    IModelFactory factory = Owl.getModelFactory();

    String text = element.getAttributeValue("text"); //$NON-NLS-1$
    if (text != null && text.length() > 0) {
      ICategory category = factory.createCategory(null, (IEntity) feed);
      category.setName(text);
      String idv = element.getAttributeValue("idv"); //$NON-NLS-1$
      if (idv != null && idv.length() > 0) {
        category.setDomain(idv);
      }
    }

    // Process subcategories
    List<?> children = element.getChildren();
    for (Iterator<?> iter = children.iterator(); iter.hasNext();) {
      Element child = (Element) iter.next();
      if ("category".equals(child.getName().toLowerCase())) { //$NON-NLS-1$
        processCategory(child, feed);
      }
    }
  }
}