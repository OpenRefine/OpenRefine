// add test for SchemaAlignment wikibase schema
describe('SchemaAlignment.setUpTabs', () => {
  let savedTemplates;
  let savedManifests;
  let preferencesOverridden = false;

  function restorePreference(name, savedValue) {
    if (savedValue === undefined || savedValue === null) {
      cy.deletePreference(name);
    } else {
      const value = typeof savedValue === 'string' ? savedValue : JSON.stringify(savedValue);
      cy.setPreference(name, encodeURIComponent(value));
    }
  }

  afterEach(() => {
    if (!preferencesOverridden) {
      return;
    }
    preferencesOverridden = false;
    restorePreference('wikibase.templates', savedTemplates);
    restorePreference('wikibase.manifests', savedManifests);
  });

  it('should create tabs', () => {
    cy.loadAndVisitProject('food.mini');
    cy.get('#extension-bar-menu-container').contains('Wikibase').click();
    cy.get('.menu-container a').contains('Edit Wikibase schema').click();

    // Check tabs
    cy.get('.main-view-panel-tab-header').should('to.exist');
    cy.get('.main-view-panel-tab-header').should('to.have.length', 4);
    cy.get('#wikibase-schema-panel').should('to.exist');
    cy.get('#wikibase-issues-panel').should('to.exist');
    cy.get('#wikibase-preview-panel').should('to.exist');
    cy.get('.schema-alignment-total-warning-count').should('to.exist');
  });

  it('should show the correct number of warnings', () => {
    cy.loadAndVisitProject('food.mini');
    cy.get('#extension-bar-menu-container').contains('Wikibase').click();
    cy.get('.menu-container a').contains('Edit Wikibase schema').click();

    // Check warnings
    cy.get('.schema-alignment-total-warning-count').should('to.contain', '1');
  });

  // Regression for #6939: manifest schema_templates must appear when the schema UI
  // opens with a Wikibase already auto-selected from the saved schema site IRI.
  // Auto-select only runs when wikibase.manifests is non-empty, and that payload
  // must not replace the built-in Commons manifest (it holds schema_templates).
  it('should populate manifest schema templates without switching Wikibase', () => {
    const openRefineUrl = Cypress.expose('OPENREFINE_URL');
    const commonsSiteIri = 'https://commons.wikimedia.org/entity/';
    const manifestTemplateName = 'Information (basic data for every Wikimedia Commons file)';
    const commonsSchema = JSON.stringify({
      entityEdits: [],
      siteIri: commonsSiteIri,
      mediaWikiApiEndpoint: 'https://commons.wikimedia.org/w/api.php',
    });
    const dummyManifests = JSON.stringify([
      {
        mediawiki: { name: 'Cypress Dummy Wikibase' },
        wikibase: { site_iri: 'http://example.invalid/entity/' },
      },
    ]);

    cy.request(openRefineUrl + '/command/core/get-preference?name=wikibase.templates').then((response) => {
      savedTemplates = response.body.value;
    });
    cy.request(openRefineUrl + '/command/core/get-preference?name=wikibase.manifests').then((response) => {
      savedManifests = response.body.value;
      preferencesOverridden = true;
    });

    // Empty object clears saved templates so the dropdown cannot pass from preferences alone.
    cy.setPreference('wikibase.templates', encodeURIComponent(JSON.stringify([{}])));
    cy.setPreference('wikibase.manifests', encodeURIComponent(dummyManifests));

    cy.loadProject('food.mini', Cypress.currentTest.title + '-' + Date.now()).then((projectId) => {
      cy.get('@token', { log: false }).then((token) => {
        cy.request({
          method: 'POST',
          url: `${openRefineUrl}/command/wikidata/save-wikibase-schema?project=${projectId}&csrf_token=${token}`,
          form: true,
          body: { schema: commonsSchema },
        }).then(() => {
          cy.visit(openRefineUrl + '/project?project=' + projectId);
          cy.waitForProjectTable();
          // loadWikibases applies the site IRI after the manifests preference returns, then
          // setUpTabs renders the instance selector. WikibaseManager is a top-level const,
          // so it is not a property of window and cannot be read as win.WikibaseManager.
          cy.get('#wikibase-instance-selector').should('have.value', 'Wikimedia Commons');

          cy.get('#extension-bar-menu-container').contains('Wikibase').click();
          cy.get('.menu-container a').contains('Edit Wikibase schema').click();

          cy.get('#wikibase-instance-selector').should('have.value', 'Wikimedia Commons');
          cy.contains('#wikibase-template-select option', manifestTemplateName).should('exist');
        });
      });
    });
  });

  // add 2 item in schema and check if issue count is updated
  it('should update the number of warnings', () => {
    cy.loadAndVisitProject('food.mini');
    cy.get('#extension-bar-menu-container').contains('Wikibase').click();
    cy.get('.menu-container a').contains('Edit Wikibase schema').click();

    // Check warnings
    cy.get('.schema-alignment-total-warning-count').should('to.contain', '1');

    cy.get('#wikibase-schema-panel').click();

    // Add 2 items
    cy.get('.wbs-toolbar button').click();
    cy.get('.wbs-toolbar button').click();

    // Check warnings
    cy.get('.schema-alignment-total-warning-count').should('to.contain', '2');
  });

  // Regression for #7285: a single-value field must not accept multiple columns
  describe('single-value field column drop validation (#7285)', () => {
    const firstColSelector = '.schema-alignment-dialog-columns-area .wbs-draggable-column:contains("NDB_No")';
    const secondColSelector = '.schema-alignment-dialog-columns-area .wbs-draggable-column:contains("Shrt_Desc")';
    const textFieldSelector = '.wbs-namedesc-value .wbs-monolingual-container:nth-child(2)';

    function openCleanSchemaWithTerm() {
      cy.loadAndVisitProject('food.mini');
      cy.get('#extension-bar-menu-container').contains('Wikibase').click();
      cy.get('.menu-container a').contains('Edit Wikibase schema').click();
      cy.get('.wbs-toolbar button').click();
      cy.get('.wbs-add-namedesc').click();
    }

    it('should accept first column, reject second column, and allow drop after removal', () => {
      openCleanSchemaWithTerm();

      // Test A: First column is accepted
      cy.dragAndDrop(firstColSelector, textFieldSelector);
      cy.get(textFieldSelector)
        .find('.wbs-restricted-column-name')
        .should('have.length', 1)
        .and('contain.text', 'NDB_No');
      cy.get(textFieldSelector).find('input').should('not.be.visible');
      cy.get(textFieldSelector).then(($el) => {
        expect($el.data('jsonValue')).to.deep.equal({
          type: 'wbstringvariable',
          columnName: 'NDB_No',
        });
      });

      // Test B: Second column is rejected when field is already occupied
      cy.dragAndDrop(secondColSelector, textFieldSelector);
      cy.get('body').trigger('mousemove', 'topLeft');
      cy.get(textFieldSelector)
        .find('.wbs-restricted-column-name')
        .should('have.length', 1)
        .and('contain.text', 'NDB_No');
      cy.get(textFieldSelector).then(($el) => {
        expect($el.data('jsonValue')).to.deep.equal({
          type: 'wbstringvariable',
          columnName: 'NDB_No',
        });
      });

      // Test C: Removing the first column allows another column to be dropped
      cy.get(textFieldSelector).find('.wbs-remove').click();
      cy.get(textFieldSelector).find('.wbs-restricted-column-name').should('have.length', 0);
      cy.get(textFieldSelector).find('input').should('be.visible');
      cy.get(textFieldSelector).then(($el) => {
        expect($el.data('jsonValue')).to.equal(null);
      });

      cy.dragAndDrop(secondColSelector, textFieldSelector);
      cy.get(textFieldSelector)
        .find('.wbs-restricted-column-name')
        .should('have.length', 1)
        .and('contain.text', 'Shrt_Desc');
      cy.get(textFieldSelector).then(($el) => {
        expect($el.data('jsonValue')).to.deep.equal({
          type: 'wbstringvariable',
          columnName: 'Shrt_Desc',
        });
      });
    });

    it('should load saved schema with a column mapping and reject additional drops', () => {
      const openRefineUrl = Cypress.expose('OPENREFINE_URL');
      const savedSchema = JSON.stringify({
        entityEdits: [
          {
            type: 'wbitemeditexpr',
            subject: {
              type: 'wbentityidvalueconstant',
              id: 'Q4115189',
              label: 'Wikidata Sandbox',
            },
            nameDescs: [
              {
                type: 'wbnamedescexpr',
                name_type: 'LABEL',
                value: {
                  type: 'wbmonolingualexpr',
                  language: { type: 'wblanguageconstant', id: 'en', label: 'English' },
                  value: { type: 'wbstringvariable', columnName: 'NDB_No' },
                },
              },
            ],
            statementGroups: [],
          },
        ],
        siteIri: 'http://www.wikidata.org/entity/',
        entityTypeSiteIRI: {
          item: 'http://www.wikidata.org/entity/',
          property: 'http://www.wikidata.org/entity/',
        },
        mediaWikiApiEndpoint: 'https://www.wikidata.org/w/api.php',
      });

      cy.loadProject('food.mini', Cypress.currentTest.title + '-' + Date.now()).then((projectId) => {
        cy.get('@token', { log: false }).then((token) => {
          cy.request({
            method: 'POST',
            url: `${openRefineUrl}/command/wikidata/save-wikibase-schema?project=${projectId}&csrf_token=${token}`,
            form: true,
            body: { schema: savedSchema },
          }).then(() => {
            cy.visit(openRefineUrl + '/project?project=' + projectId);
            cy.waitForProjectTable();
            cy.get('#extension-bar-menu-container').contains('Wikibase').click();
            cy.get('.menu-container a').contains('Edit Wikibase schema').click();

            cy.get(textFieldSelector)
              .find('.wbs-restricted-column-name')
              .should('have.length', 1)
              .and('contain.text', 'NDB_No');
            cy.get(textFieldSelector).then(($el) => {
              expect($el.data('jsonValue')).to.deep.equal({
                type: 'wbstringvariable',
                columnName: 'NDB_No',
              });
            });

            // Reject dropping a second column onto the pre-populated field
            cy.dragAndDrop(secondColSelector, textFieldSelector);
            cy.get('body').trigger('mousemove', 'topLeft');
            cy.get(textFieldSelector)
              .find('.wbs-restricted-column-name')
              .should('have.length', 1)
              .and('contain.text', 'NDB_No');
            cy.get(textFieldSelector).then(($el) => {
              expect($el.data('jsonValue')).to.deep.equal({
                type: 'wbstringvariable',
                columnName: 'NDB_No',
              });
            });
          });
        });
      });
    });

    it('should preserve normal constant text input and validation', () => {
      openCleanSchemaWithTerm();

      cy.get(textFieldSelector).find('input').type('Sample Label');
      cy.get(textFieldSelector).find('input').trigger('change');
      cy.get(textFieldSelector).find('input').blur();
      cy.get(textFieldSelector).find('input').should('have.class', 'wbs-validated-input');
      cy.get(textFieldSelector).then(($el) => {
        expect($el.data('jsonValue')).to.deep.equal({
          type: 'wbstringconstant',
          value: 'Sample Label',
        });
      });
    });
  });
});
