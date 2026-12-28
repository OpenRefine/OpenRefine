describe('Reconciliation service manifest', () => {
  const serviceUrl = 'https://reconcile.example.test/api';
  const preference = 'reconciliation.standardServices';
  const manifest = {
    name: 'Fixture reconciliation service',
    identifierSpace: 'urn:fixture:id',
    schemaSpace: 'urn:fixture:schema',
    defaultTypes: [{ id: 'updated', name: 'Updated type' }],
  };
  const savedService = {
    ...manifest,
    url: serviceUrl,
    defaultTypes: [{ id: 'old', name: 'Old type' }],
    documentation: 'https://reconcile.example.test/old-docs',
    ui: { handler: 'ReconStandardServicePanel', access: 'json' },
  };
  let previousPreference;

  beforeEach(() => {
    cy.request(`${Cypress.expose('OPENREFINE_URL')}/command/core/get-preference?name=${preference}`).then(
      ({ body }) => {
        previousPreference = body.value;
        const services = (JSON.parse(previousPreference) || []).filter(({ url }) => url !== serviceUrl);
        cy.setPreference(preference, encodeURIComponent(JSON.stringify([...services, savedService])));
      }
    );
    cy.intercept('POST', '**/command/core/guess-types-of-column?*', {
      body: { code: 'ok', types: [] },
    }).as('guessTypes');
    cy.loadAndVisitProject([['City'], ['Berlin']]);
    cy.columnActionClick('City', ['Reconcile', 'Start reconciling…']);
    cy.contains('.recon-service-entry', manifest.name).click();
  });

  afterEach(() => {
    if (previousPreference == null) {
      cy.deletePreference(preference);
    } else {
      cy.setPreference(preference, encodeURIComponent(previousPreference));
    }
  });

  it('uses and saves the refreshed manifest before guessing types', () => {
    cy.intercept('GET', serviceUrl, { body: manifest }).as('refreshManifest');
    cy.get('[bind="nextButton"]').click();
    cy.wait('@refreshManifest');
    cy.wait('@guessTypes');

    cy.contains('label', 'Updated type').should('be.visible');
    cy.get('[bind="documentationLink"]').should('not.be.visible');
    cy.request(`${Cypress.expose('OPENREFINE_URL')}/command/core/get-preference?name=${preference}`).then(
      ({ body }) => {
        const service = JSON.parse(body.value).find(({ url }) => url === serviceUrl);
        expect(service).to.deep.equal({ ...manifest, url: serviceUrl, ui: savedService.ui });
      }
    );
  });

  it('falls back to JSONP when the JSON request fails', () => {
    cy.intercept('GET', `${serviceUrl}*`, (request) => {
      if (request.query.callback) {
        request.reply({
          headers: { 'content-type': 'application/javascript' },
          body: `${request.query.callback}(${JSON.stringify(manifest)});`,
        });
      } else {
        request.reply({ statusCode: 503 });
      }
    }).as('refreshManifest');
    cy.get('[bind="nextButton"]').click();
    cy.wait('@refreshManifest');
    cy.wait('@refreshManifest').its('request.query.callback').should('be.a', 'string');
    cy.wait('@guessTypes');
    cy.contains('label', 'Updated type').should('be.visible');
  });

  it('keeps the selection available for retry when the service is unavailable', () => {
    cy.intercept('GET', `${serviceUrl}*`, { statusCode: 503 }).as('refreshManifest');
    cy.get('[bind="nextButton"]').click();
    cy.wait('@refreshManifest');
    cy.wait('@refreshManifest');

    cy.contains('.dialog-body', 'Error contacting recon service').should('be.visible');
    cy.get('[bind="okButton"]').click();
    cy.get('[bind="nextButton"]').should('be.enabled');
    cy.get('@guessTypes.all').should('have.length', 0);
    cy.request(`${Cypress.expose('OPENREFINE_URL')}/command/core/get-preference?name=${preference}`).then(
      ({ body }) => {
        const service = JSON.parse(body.value).find(({ url }) => url === serviceUrl);
        expect(service).to.deep.equal(savedService);
      }
    );
  });
});
