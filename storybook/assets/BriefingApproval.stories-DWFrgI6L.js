import{n as e}from"./rolldown-runtime-DkW27tQK.js";import{t}from"./react-B6tGW3fj.js";import{t as n}from"./jsx-runtime-ATHzeHXA.js";import{n as r,t as i}from"./Alert-DrV-OWU9.js";import{n as a,t as o}from"./Button-3agNnlKw.js";import{n as s,t as c}from"./Form-B1oZmWzu.js";import{n as l,t as u}from"./Modal-B9DjtROo.js";import{n as d,t as f}from"./index.esm-3Xk-vTKq.js";import{i as p,r as m,t as h,u as g}from"./consentBriefings-PQ5DwQtU.js";function _({briefing:e,isAdmin:t}){let{id:n,betaTestMode:r,locked:a,protocolReference:s}=e,[l,f]=(0,v.useState)(!1),m=p(n),_=g(n),{register:S,handleSubmit:C,reset:w,formState:{errors:T}}=d(),E=r?x(e):void 0,D=()=>{w({protocolReference:s}),f(!0)},O=()=>f(!1);return(0,y.jsxs)(i,{variant:r?`warning`:`success`,className:`d-print-none`,"data-testid":`BriefingApproval`,children:[(0,y.jsxs)(`p`,{children:[(0,y.jsxs)(`strong`,{children:[h(e),`.`]}),` `,r?`Players are told that this is only a test, and their data can't be used for research.`:`Players see the reference above the title. If anybody changes the text, the briefing needs a new approval.`]}),E&&(0,y.jsx)(`p`,{className:`mb-0`,children:E}),!t&&!E&&r&&(0,y.jsx)(`p`,{className:`mb-0`,children:`Download it, and submit it to the Human Subjects Committee. Once the committee has approved it, an admin can approve it here.`}),t&&!E&&(0,y.jsx)(o,{size:`sm`,className:`me-2`,onClick:D,children:r?`Approve`:`Correct the reference`}),t&&!r&&!a&&(0,y.jsx)(o,{size:`sm`,variant:`outline-danger`,disabled:_.isLoading,onClick:()=>window.confirm(b)&&_.mutate(),children:`Take the approval away`}),(0,y.jsx)(u,{show:l,onHide:O,"data-testid":`BriefingApproval-modal`,children:(0,y.jsxs)(c,{onSubmit:C(e=>m.mutate(e,{onSuccess:O})),noValidate:!0,children:[(0,y.jsx)(u.Header,{closeButton:!0,children:(0,y.jsx)(u.Title,{children:r?`Approve this briefing`:`Correct the reference`})}),(0,y.jsxs)(u.Body,{children:[r&&(0,y.jsx)(`p`,{children:`Do this only after the Human Subjects Committee has approved exactly this text, or decided that it is exempt. Players will no longer be told that it is only a test, and the data of those who say yes can be used for research.`}),(0,y.jsxs)(c.Group,{controlId:`BriefingApproval-reference`,children:[(0,y.jsx)(c.Label,{children:`Protocol number or exemption reference`}),(0,y.jsx)(c.Control,{isInvalid:!!T.protocolReference,...S(`protocolReference`,{validate:e=>!!e?.trim()||`Enter the protocol number or exemption reference.`,maxLength:{value:255,message:`The reference can have at most 255 characters.`}})}),(0,y.jsx)(c.Control.Feedback,{type:`invalid`,children:T.protocolReference?.message}),(0,y.jsx)(c.Text,{children:`Players see this above the title.`})]})]}),(0,y.jsxs)(u.Footer,{children:[(0,y.jsx)(o,{variant:`secondary`,onClick:O,children:`Cancel`}),(0,y.jsx)(o,{type:`submit`,disabled:m.isLoading,children:r?`Approve`:`Save`})]})]})})]})}var v,y,b,x;function S(){return(S=e((()=>{v=t(),r(),a(),s(),l(),f(),m(),y=n(),b=`Players will be told that this is only a test, until somebody approves the briefing again. Continue?`,x=({locked:e,content:t})=>{if(e)return`This briefing is in a game as a test, so it can't be approved. Its players were told that their data won't be used for research. If no player has decided about it yet, take it off the game first: List Games has a Consent Briefings button for each game. Otherwise, duplicate it, approve the copy, and choose the copy for the game. Players will then be asked again.`;if(!t?.complete)return`This briefing isn't complete yet, so it can't be approved. It needs a title, and each section needs a text, or has to be marked as not applicable.`},_.__docgenInfo={description:`Whether a briefing is approved, and for admins, buttons to approve it, to
correct its reference and to take the approval away (see issue #512).`,methods:[],displayName:`BriefingApproval`}})))()}var C,w,T,E,D,O,k,A,j;function M(){return(M=e((()=>{S(),C={title:`components/ConsentBriefings/BriefingApproval`,component:_},w={id:7,betaTestMode:!0,protocolReference:null,locked:!1,content:{title:`HappyCows research study`,complete:!0}},T={...w,betaTestMode:!1,protocolReference:`HSC-1234`},E={args:{briefing:w,isAdmin:!0}},D={args:{briefing:w,isAdmin:!1}},O={args:{briefing:{...w,locked:!0},isAdmin:!0}},k={args:{briefing:{...w,content:null},isAdmin:!0}},A={args:{briefing:T,isAdmin:!0}},j=[`Draft`,`DraftForAnInstructor`,`TestInAGame`,`NotComplete`,`Approved`],E.parameters={...E.parameters,docs:{...E.parameters?.docs,source:{originalSource:`{
  args: {
    briefing: draft,
    isAdmin: true
  }
}`,...E.parameters?.docs?.source}}},D.parameters={...D.parameters,docs:{...D.parameters?.docs,source:{originalSource:`{
  args: {
    briefing: draft,
    isAdmin: false
  }
}`,...D.parameters?.docs?.source}}},O.parameters={...O.parameters,docs:{...O.parameters?.docs,source:{originalSource:`{
  args: {
    briefing: {
      ...draft,
      locked: true
    },
    isAdmin: true
  }
}`,...O.parameters?.docs?.source}}},k.parameters={...k.parameters,docs:{...k.parameters?.docs,source:{originalSource:`{
  args: {
    briefing: {
      ...draft,
      content: null
    },
    isAdmin: true
  }
}`,...k.parameters?.docs?.source}}},A.parameters={...A.parameters,docs:{...A.parameters?.docs,source:{originalSource:`{
  args: {
    briefing: approved,
    isAdmin: true
  }
}`,...A.parameters?.docs?.source}}}})))()}M();export{A as Approved,E as Draft,D as DraftForAnInstructor,k as NotComplete,O as TestInAGame,j as __namedExportsOrder,C as default};